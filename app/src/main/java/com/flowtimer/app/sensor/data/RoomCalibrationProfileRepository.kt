package com.flowtimer.app.sensor.data

import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.CalibrationProfileRepository
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.PromotionResult
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import com.flowtimer.sensor.domain.SensorFailure
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.TemplateMatcher
import com.flowtimer.sensor.domain.calibration.ProfileLearningPolicy
import androidx.room3.withWriteTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Room-basierte Implementierung des [CalibrationProfileRepository] (B-11, 261026-2A).
 *
 * Drei Regeln tragen die Klasse:
 *
 * 1. **Jede Schreibaktion läuft in einer `withWriteTransaction`.** Read-Modify-Write
 *    über mehrere DAO-Aufrufe ohne Transaktion konnte zwei ACTIVE-Zeilen pro
 *    Übung/Gerät hinterlassen, wenn dazwischen etwas fehlschlug. Serialisierung
 *    kommt aus der Datenbank, nicht aus einer In-Memory-Mutex.
 * 2. **Revisionen sind append-only Identität.** Neu vergeben wird über dem Maximum
 *    der gesamten Historie *einschließlich* RETIRED — nach einem Rollback darf die
 *    Nummer der zurückgerollten Revision nicht wiederverwendet werden.
 * 3. **Korrupte Daten werden abgelehnt, nicht repariert.** Kein `mapNotNull`, das
 *    eine zerlegte Achse stillschweigend verkürzt, und kein Enum-Fallback, der aus
 *    einem unbekannten Status ein lebendiges ACTIVE-Profil macht. Ablehnen heißt:
 *    die Übung gilt als unkalibriert und muss neu kalibriert werden.
 */
class RoomCalibrationProfileRepository(
    private val db: FlowtimerDatabase,
) : CalibrationProfileRepository {

    private val dao = db.calibrationProfileDao()

    /**
     * Beobachtbarer Profilzustand für Invalidierung und UI.
     *
     * Beobachtet bewusst die *ganze* Historie statt nur `status = 'ACTIVE'`: eine
     * Zeile mit unbekanntem Status-String würde von einem gefilterten Query
     * verschluckt und sähe aus wie „nie kalibriert". So wird sie als
     * [ProfileState.Recalibrate] sichtbar.
     */
    fun observeState(exerciseId: String, deviceId: String): Flow<ProfileState> =
        dao.observeHistory(exerciseId, deviceId).map { resolveState(it) }

    /** Per exercise/device summary for management screens (plan §4.9). */
    data class ProfileSummary(
        val exerciseId: String,
        val deviceId: String,
        val state: ProfileState,
        val updatedAtMs: Long,
    )

    /**
     * All exercise/device pairs with their resolved state, newest first.
     * Uses the same [resolveState] rule as the live path so UI and pipeline
     * can never disagree about what "calibrated" means.
     */
    fun observeSummaries(): Flow<List<ProfileSummary>> =
        dao.observeAll().map { rows ->
            rows
                .groupBy { it.exerciseId to it.deviceId }
                .map { (pair, group) ->
                    ProfileSummary(
                        exerciseId = pair.first,
                        deviceId = pair.second,
                        state = resolveState(group),
                        updatedAtMs = group.maxOf { it.updatedAtMs },
                    )
                }
                .sortedByDescending { it.updatedAtMs }
        }

    /** Distinct exercises with a ready profile (settings compact line). */
    fun observeCalibratedExerciseCount(): Flow<Int> =
        observeSummaries().map { summaries ->
            summaries
                .filter { it.state is ProfileState.Ready }
                .map { it.exerciseId }
                .toSet()
                .size
        }

    /** Most recently used device, for direct-connect fallbacks. */
    suspend fun lastDeviceId(): String? = dao.lastDeviceId()

    /**
     * Aktive Revision für die Live-Pipeline ([RepCounterController] hängt hier
     * per Methodenreferenz dran). Ein abgelehntes Profil erscheint als `null`:
     * für die Pipeline ist „korrupt" dasselbe wie „nicht kalibriert". Wer den
     * Unterschied wissen muss, nimmt [observeState].
     */
    fun observeActive(exerciseId: String, deviceId: String): Flow<CalibrationProfile?> =
        observeState(exerciseId, deviceId).map { (it as? ProfileState.Ready)?.profile }

    override suspend fun load(exerciseId: String, deviceId: String): SensorResult<CalibrationProfile?> =
        guard("calibration load") {
            when (val state = resolveState(dao.historyFor(exerciseId, deviceId))) {
                is ProfileState.Empty -> null
                is ProfileState.Ready -> state.profile
                // Ablehnen statt „kein Profil" melden: derselbe Effekt für den
                // Aufrufer, aber die Korruption bleibt diagnostizierbar.
                is ProfileState.Recalibrate -> throw ProfileValidationException(state.detail)
            }
        }

    override suspend fun loadHistory(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<List<CalibrationProfile>> =
        guard("calibration history") {
            dao.historyFor(exerciseId, deviceId).map { it.toDomainStrict() }
        }

    /**
     * Eine Auflösungsregel für Live-Pfad und UI, damit beide nie
     * auseinanderlaufen. [rows] kommt aus `ORDER BY revision DESC`.
     */
    private fun resolveState(rows: List<CalibrationProfileEntity>): ProfileState {
        val known = ProfileStatus.entries.mapTo(HashSet()) { it.name }
        // Bei Altlasten mit mehreren ACTIVE gewinnt die höchste Revision.
        val active = rows.firstOrNull { it.status == ProfileStatus.ACTIVE.name }
        val unknown = rows.firstOrNull { it.status !in known }
        return when {
            active != null -> try {
                ProfileState.Ready(active.toDomainStrict())
            } catch (e: ProfileValidationException) {
                ProfileState.Recalibrate(e.message ?: "profile rejected")
            }
            unknown != null -> ProfileState.Recalibrate(
                "unknown status '${unknown.status}' in revision ${unknown.revision}",
            )
            else -> ProfileState.Empty
        }
    }

    /**
     * Speichert [profile] unter seiner *mitgebrachten* Revision. Der Vertrag
     * nummeriert nichts um — Revisionsvergabe ist Sache von [saveNewRevision].
     *
     * Idempotenz gilt nur für inhaltlich identische Payloads: dieselbe Revision
     * mit anderer `parentRevision` ist ein Identitätswechsel und wird abgelehnt.
     */
    override suspend fun save(profile: CalibrationProfile): SensorResult<Unit> =
        guard("calibration save") {
            val normalized = profile.normalizedAxis()
            validateProfile(normalized)
            db.withWriteTransaction {
                val existing = dao.byRevision(normalized.exerciseId, normalized.deviceId, normalized.revision)
                if (existing != null) {
                    // Plan §6.2.1: same revision with different payload is a
                    // conflict, never a silent overwrite. Compared over all
                    // domain fields (entity rowId/updatedAtMs excluded by
                    // construction of the domain object).
                    val existingDomain =
                        try {
                            existing.toDomainStrict()
                        } catch (e: ProfileValidationException) {
                            throw StaleProfileStateException(
                                "revision ${normalized.revision} already exists but is corrupt, refusing to overwrite",
                            )
                        }
                    if (existingDomain != normalized) {
                        throw StaleProfileStateException(
                            "revision ${normalized.revision} already exists with a different payload, " +
                                "refusing to overwrite",
                        )
                    }
                }
                when (normalized.status) {
                    ProfileStatus.ACTIVE -> {
                        val old = dao.activeFor(normalized.exerciseId, normalized.deviceId)
                        if (old != null && old.revision != normalized.revision) {
                            dao.update(old.copy(status = ProfileStatus.RETIRED.name))
                        }
                    }
                    ProfileStatus.CANDIDATE -> {
                        // Die aktive Revision bleibt unangetastet; ein früherer
                        // Kandidat derselben Kombination wird verrentet, damit
                        // nie zwei Kandidaten gleichzeitig um Promotion kämpfen.
                        val old = dao.candidateFor(normalized.exerciseId, normalized.deviceId)
                        if (old != null && old.revision != normalized.revision) {
                            dao.update(old.copy(status = ProfileStatus.RETIRED.name))
                        }
                    }
                    ProfileStatus.RETIRED -> Unit
                }
                upsert(normalized, existing)
            }
        }

    /**
     * Legt eine neue Revision über dem Maximum der gesamten Historie an und macht
     * sie aktiv. Liefert das Profil mit der *tatsächlich* vergebenen Revision,
     * damit der Aufrufer nicht raten muss.
     *
     * [expectedActiveRevision] ist die Optimistic-Lock: hat sich die aktive
     * Revision inzwischen geändert (zweiter Lernlauf, Rollback, anderes Gerät),
     * wird abgelehnt statt stillschweigend auf einer veralteten Basis zu bauen.
     */
    suspend fun saveNewRevision(
        draft: CalibrationProfile,
        expectedActiveRevision: Int?,
    ): SensorResult<CalibrationProfile> =
        guard("calibration saveNewRevision") {
            db.withWriteTransaction {
                val active = dao.activeFor(draft.exerciseId, draft.deviceId)
                if (active?.revision != expectedActiveRevision) {
                    throw StaleProfileStateException(
                        "expected active revision $expectedActiveRevision but found ${active?.revision}",
                    )
                }
                val assigned = (dao.maxRevision(draft.exerciseId, draft.deviceId) ?: 0) + 1
                val stored = draft.normalizedAxis().copy(
                    revision = assigned,
                    parentRevision = expectedActiveRevision,
                    status = ProfileStatus.ACTIVE,
                    validatedSetCount = 0,
                )
                validateProfile(stored)
                if (active != null) {
                    dao.update(active.copy(status = ProfileStatus.RETIRED.name))
                }
                dao.insert(stored.toEntity())
                stored
            }
        }

    /**
     * Plan §6.2.2: allocates a CANDIDATE revision above the maximum of the
     * whole history (incl. RETIRED) and binds it to [expectedActiveRevision]
     * as parent. Revision/status of the incoming draft are app-layer
     * decisions — the core refiner may propose parameters, never identities.
     * In V1 shadow mode this is intentionally NOT called by the learner.
     */
    suspend fun saveCandidateRevision(
        draft: CalibrationProfile,
        expectedActiveRevision: Int?,
    ): SensorResult<CalibrationProfile> =
        guard("calibration saveCandidateRevision") {
            db.withWriteTransaction {
                val active = dao.activeFor(draft.exerciseId, draft.deviceId)
                if (active?.revision != expectedActiveRevision) {
                    throw StaleProfileStateException(
                        "expected active revision $expectedActiveRevision but found ${active?.revision}",
                    )
                }
                val assigned = (dao.maxRevision(draft.exerciseId, draft.deviceId) ?: 0) + 1
                val stored = draft.normalizedAxis().copy(
                    revision = assigned,
                    parentRevision = expectedActiveRevision,
                    status = ProfileStatus.CANDIDATE,
                    validatedSetCount = 0,
                )
                validateProfile(stored)
                val oldCandidate = dao.candidateFor(stored.exerciseId, stored.deviceId)
                if (oldCandidate != null) {
                    dao.update(oldCandidate.copy(status = ProfileStatus.RETIRED.name))
                }
                dao.insert(stored.toEntity())
                stored
            }
        }

    override suspend fun noteValidatedSet(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<PromotionResult> =
        guard("calibration promotion") {
            db.withWriteTransaction {
                val candidate = dao.candidateFor(exerciseId, deviceId)
                    ?: return@withWriteTransaction PromotionResult.NO_CANDIDATE
                promoteIfReady(exerciseId, deviceId, candidate, candidate.validatedSetCount + 1)
            }
        }

    /**
     * Wie [noteValidatedSet], aber an die Erwartung des Aufrufers gebunden:
     * nur der Kandidat mit [expectedCandidateRevision] zählt, und jeder
     * [setToken] zählt höchstens einmal.
     *
     * Verhindert, dass ein Lernlauf einen *ausgetauschten* Kandidaten mit Beweisen
     * für einen alten hochzählt. Die Token-Deduplizierung ist bewusst in-memory:
     * sie überlebt keinen Prozessneustart. Die dauerhafte, pro gespeichertem Set
     * belegte Wahrheit gehört zum Learner (2B), nicht zu dieser Tabelle.
     */
    suspend fun noteValidatedSetFor(
        exerciseId: String,
        deviceId: String,
        expectedCandidateRevision: Int,
        setToken: String,
        /** Plan §6.2.3: candidate counts only while its parent stays active. */
        expectedParentRevision: Int? = null,
    ): SensorResult<SetValidationOutcome> =
        guard("calibration validation") {
            val key = tokenKey(exerciseId, deviceId, expectedCandidateRevision)
            val duplicate = synchronized(seenTokens) { setToken in seenTokens[key].orEmpty() }
            if (duplicate) return@guard SetValidationOutcome.DUPLICATE_TOKEN

            val outcome = db.withWriteTransaction {
                val candidate = dao.candidateFor(exerciseId, deviceId)
                    ?: return@withWriteTransaction SetValidationOutcome.NO_CANDIDATE
                if (candidate.revision != expectedCandidateRevision) {
                    throw StaleProfileStateException(
                        "expected candidate revision $expectedCandidateRevision but found ${candidate.revision}",
                    )
                }
                if (expectedParentRevision != null) {
                    val active = dao.activeFor(exerciseId, deviceId)
                    if (candidate.parentRevision != expectedParentRevision ||
                        active?.revision != expectedParentRevision
                    ) {
                        throw StaleProfileStateException(
                            "candidate parent $expectedParentRevision is no longer the active revision " +
                                "(active=${active?.revision})",
                        )
                    }
                }
                val result = promoteIfReady(exerciseId, deviceId, candidate, candidate.validatedSetCount + 1)
                when (result) {
                    PromotionResult.PROMOTED -> SetValidationOutcome.PROMOTED
                    PromotionResult.PENDING -> SetValidationOutcome.PENDING
                    PromotionResult.NO_CANDIDATE -> SetValidationOutcome.NO_CANDIDATE
                }
            }
            if (outcome == SetValidationOutcome.PENDING || outcome == SetValidationOutcome.PROMOTED) {
                rememberToken(key, setToken)
            }
            outcome
        }

    override suspend fun rollback(exerciseId: String, deviceId: String): SensorResult<Boolean> =
        guard("calibration rollback") {
            db.withWriteTransaction {
                val active = dao.activeFor(exerciseId, deviceId)
                    ?: return@withWriteTransaction false
                val parentRevision = active.parentRevision
                    ?: return@withWriteTransaction false
                val parent = dao.byRevision(exerciseId, deviceId, parentRevision)
                    ?: return@withWriteTransaction false
                // Strikt validieren, bevor die Elternrevision aktiv wird: ein
                // Rollback auf korrupte Daten ist schlechter als keiner.
                validateProfile(parent.toDomainStrict())
                dao.update(active.copy(status = ProfileStatus.RETIRED.name))
                dao.update(parent.copy(status = ProfileStatus.ACTIVE.name, validatedSetCount = 0))
                true
            }
        }

    override suspend fun delete(exerciseId: String, deviceId: String): SensorResult<Unit> =
        guard("calibration delete") {
            db.withWriteTransaction {
                dao.deleteAll(exerciseId, deviceId)
            }
            forgetTokens(exerciseId, deviceId)
        }

    /** Vergessen eines Geräts räumt seine Profile weg — Trennen allein nicht. */
    suspend fun deleteForDevice(deviceId: String): SensorResult<Unit> =
        guard("calibration deleteForDevice") {
            db.withWriteTransaction {
                dao.deleteForDevice(deviceId)
            }
            synchronized(seenTokens) {
                seenTokens.keys.removeAll { it.deviceSegment() == deviceId }
            }
        }

    /**
     * Prüft die Revisionskette, ohne sie zu reparieren. Ein fehlender Elternteil
     * wird *gemeldet*, nicht erfunden: die aktive Revision selbst kann völlig
     * brauchbar sein, nur ihre Herkunftslücke ist es nicht.
     */
    suspend fun chainIntegrity(exerciseId: String, deviceId: String): SensorResult<ChainReport> =
        guard("calibration chain") {
            val rows = dao.historyFor(exerciseId, deviceId)
            val revisions = rows.map { it.revision }.toSet()
            val dangling = rows
                .filter { it.parentRevision != null && it.parentRevision !in revisions }
                .map { it.revision to it.parentRevision }
            val activeCount = rows.count { it.status == ProfileStatus.ACTIVE.name }
            val candidateCount = rows.count { it.status == ProfileStatus.CANDIDATE.name }
            ChainReport(
                revisions = rows.map { it.revision }.sorted(),
                danglingParents = dangling,
                activeCount = activeCount,
                candidateCount = candidateCount,
            )
        }

    // --- Transaktionsinterne Bausteine -------------------------------------

    private suspend fun promoteIfReady(
        exerciseId: String,
        deviceId: String,
        candidate: CalibrationProfileEntity,
        newCount: Int,
    ): PromotionResult {
        if (newCount < ProfileLearningPolicy.PROMOTION_SETS) {
            dao.update(candidate.copy(validatedSetCount = newCount))
            return PromotionResult.PENDING
        }
        val oldActive = dao.activeFor(exerciseId, deviceId)
        if (oldActive != null && oldActive.revision != candidate.revision) {
            dao.update(oldActive.copy(status = ProfileStatus.RETIRED.name))
        }
        dao.update(candidate.copy(status = ProfileStatus.ACTIVE.name, validatedSetCount = 0))
        return PromotionResult.PROMOTED
    }

    private suspend fun upsert(
        profile: CalibrationProfile,
        existing: CalibrationProfileEntity?,
    ) {
        if (existing != null) {
            dao.update(profile.toEntity(existing.rowId))
        } else {
            dao.insert(profile.toEntity())
        }
    }

    // --- Token-Buchführung (in-memory, prozesslokal) ------------------------

    private val seenTokens = HashMap<String, MutableSet<String>>()

    private fun rememberToken(key: String, token: String) = synchronized(seenTokens) {
        val bucket = seenTokens.getOrPut(key) { LinkedHashSet() }
        bucket.add(token)
        while (bucket.size > MAX_TOKENS_PER_REVISION) {
            val oldest = bucket.iterator().next()
            bucket.remove(oldest)
        }
        while (seenTokens.size > MAX_TRACKED_REVISIONS) {
            seenTokens.remove(seenTokens.keys.iterator().next())
        }
    }

    private fun forgetTokens(exerciseId: String, deviceId: String) = synchronized(seenTokens) {
        val prefix = tokenPrefix(exerciseId, deviceId)
        seenTokens.keys.removeAll { it.startsWith(prefix) }
    }

    /** Schlüssel layout: `exerciseId|deviceId|revision` — Gerät steht in der Mitte. */
    private fun tokenKey(exerciseId: String, deviceId: String, revision: Int) =
        "${tokenPrefix(exerciseId, deviceId)}$revision"

    private fun tokenPrefix(exerciseId: String, deviceId: String) = "$exerciseId|$deviceId|"

    private fun String.deviceSegment(): String = substringAfter('|', "").substringBefore('|', "")

    // --- Fehlerabbildung ----------------------------------------------------

    private suspend fun <T> guard(context: String, block: suspend () -> T): SensorResult<T> =
        try {
            SensorResult.Success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: ProfileValidationException) {
            SensorResult.failure(SensorFailure.ProfileInvalid("$context rejected: ${e.message}"))
        } catch (e: StaleProfileStateException) {
            SensorResult.failure(SensorFailure.ProfileStale("$context stale: ${e.message}"))
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("$context failed: ${e.message}"))
        }

    companion object {
        private const val MAX_TOKENS_PER_REVISION = 64
        private const val MAX_TRACKED_REVISIONS = 64
    }
}

/** Beobachtbarer Zustand eines Übung/Gerät-Paares. */
sealed interface ProfileState {
    data object Empty : ProfileState
    data class Ready(val profile: CalibrationProfile) : ProfileState

    /**
     * Profil vorhanden, aber abgelehnt. Die Übung gilt damit als unkalibriert —
     * bewusste Fail-Closed-Entscheidung statt einer reparierten Schätzung.
     */
    data class Recalibrate(val detail: String) : ProfileState
}

/** Ergebnis der token-gebundenen Validierung. */
enum class SetValidationOutcome {
    PROMOTED,
    PENDING,
    DUPLICATE_TOKEN,
    NO_CANDIDATE,
}

/** Befund der Revisionskette — Meldung, keine Reparatur. */
data class ChainReport(
    val revisions: List<Int>,
    /** Revision zu fehlender parentRevision. */
    val danglingParents: List<Pair<Int, Int?>>,
    val activeCount: Int,
    val candidateCount: Int,
) {
    val isConsistent: Boolean
        get() = danglingParents.isEmpty() && activeCount <= 1 && candidateCount <= 1
}

internal class ProfileValidationException(message: String) : RuntimeException(message)

internal class StaleProfileStateException(message: String) : RuntimeException(message)

// --- Strikte Abbildung Entity <-> Domäne --------------------------------

private fun CalibrationProfileEntity.toDomainStrict(): CalibrationProfile {
    val profile = CalibrationProfile(
        exerciseId = exerciseId,
        deviceId = deviceId,
        rotationAxis = rotationAxis.toFiniteVector("rotationAxis", AXIS_COMPONENTS),
        gyroBias = gyroBias.toFiniteVector("gyroBias", AXIS_COMPONENTS),
        repTemplate = repTemplate.toFiniteVector("repTemplate", TemplateMatcher.TEMPLATE_LENGTH),
        expectedProminence = expectedProminence,
        qualityScore = qualityScore,
        schemaVersion = schemaVersion,
        engineVersion = engineVersion.toEnumOrReject<RepEngineVersion>("engineVersion"),
        signalKind = signalKind.toEnumOrReject<RepSignalKind>("signalKind"),
        detectionThreshold = detectionThreshold,
        noiseFloor = noiseFloor,
        expectedDurationMs = expectedDurationMs,
        revision = revision,
        parentRevision = parentRevision,
        status = status.toEnumOrReject<ProfileStatus>("status"),
        validatedSetCount = validatedSetCount,
        accelThreshold = accelThreshold,
        templateThreshold = templateThreshold,
        minQualityScore = minQualityScore,
        dtwBand = dtwBand,
    )
    validateProfile(profile)
    return profile
}

private fun CalibrationProfile.toEntity(rowId: Long = 0): CalibrationProfileEntity =
    CalibrationProfileEntity(
        rowId = rowId,
        exerciseId = exerciseId,
        deviceId = deviceId,
        revision = revision,
        parentRevision = parentRevision,
        status = status.name,
        validatedSetCount = validatedSetCount,
        schemaVersion = schemaVersion,
        engineVersion = engineVersion.name,
        signalKind = signalKind.name,
        rotationAxis = rotationAxis.joinToString(","),
        gyroBias = gyroBias.joinToString(","),
        repTemplate = repTemplate.joinToString(","),
        expectedProminence = expectedProminence,
        qualityScore = qualityScore,
        detectionThreshold = detectionThreshold,
        noiseFloor = noiseFloor,
        expectedDurationMs = expectedDurationMs,
        accelThreshold = accelThreshold,
        templateThreshold = templateThreshold,
        minQualityScore = minQualityScore,
        dtwBand = dtwBand,
        updatedAtMs = System.currentTimeMillis(),
    )

/**
 * Gemeinsame Prüfung für beide Richtungen. Alles, was hier durchfällt, wird
 * abgelehnt statt auf einen Default gezogen.
 */
internal fun validateProfile(profile: CalibrationProfile) {
    fun reject(why: String): Nothing = throw ProfileValidationException(why)

    if (profile.exerciseId.isBlank()) reject("exerciseId is blank")
    if (profile.deviceId.isBlank()) reject("deviceId is blank")

    if (profile.schemaVersion != CalibrationProfile.PROFILE_SCHEMA_VERSION) {
        reject(
            "schemaVersion ${profile.schemaVersion} is not supported " +
                "(expected ${CalibrationProfile.PROFILE_SCHEMA_VERSION})",
        )
    }

    val axis = profile.rotationAxis
    if (axis.size != AXIS_COMPONENTS) reject("rotationAxis needs $AXIS_COMPONENTS components, got ${axis.size}")
    if (axis.any { !it.isFinite() }) reject("rotationAxis contains a non-finite component")
    val norm = sqrt(axis.sumOf { it * it })
    // Eine Achse ohne Richtung kann keine Gyro-Projektion tragen.
    if (norm <= AXIS_NORM_EPSILON) reject("rotationAxis has no direction (norm $norm)")
    // Plan §6.2.5: writes are normalized to unit length; reads tolerate
    // legacy rows but reject wildly off-norm axes as corrupt.
    if (norm !in AXIS_NORM_MIN..AXIS_NORM_MAX) {
        reject("rotationAxis norm $norm outside tolerated range $AXIS_NORM_MIN..$AXIS_NORM_MAX")
    }

    val bias = profile.gyroBias
    if (bias.size != AXIS_COMPONENTS) reject("gyroBias needs $AXIS_COMPONENTS components, got ${bias.size}")
    if (bias.any { !it.isFinite() }) reject("gyroBias contains a non-finite component")

    val template = profile.repTemplate
    if (template.size != TemplateMatcher.TEMPLATE_LENGTH) {
        reject("repTemplate needs ${TemplateMatcher.TEMPLATE_LENGTH} samples, got ${template.size}")
    }
    if (template.any { !it.isFinite() }) reject("repTemplate contains a non-finite sample")
    if (template.all { abs(it - template.first()) <= TEMPLATE_FLAT_EPSILON }) {
        reject("repTemplate is flat — no rep shape to match against")
    }

    if (!profile.expectedProminence.isFinite() || profile.expectedProminence <= 0.0) {
        reject("expectedProminence must be finite and > 0, got ${profile.expectedProminence}")
    }
    if (!profile.detectionThreshold.isFinite() || profile.detectionThreshold <= 0.0) {
        reject("detectionThreshold must be finite and > 0, got ${profile.detectionThreshold}")
    }
    if (!profile.noiseFloor.isFinite() || profile.noiseFloor < 0.0) {
        reject("noiseFloor must be finite and >= 0, got ${profile.noiseFloor}")
    }
    if (!profile.expectedDurationMs.isFinite() || profile.expectedDurationMs <= 0.0) {
        reject("expectedDurationMs must be finite and > 0, got ${profile.expectedDurationMs}")
    }
    // 0.0 ist hier gültig und bedeutet „Accel-Kanal nicht kalibriert".
    if (!profile.accelThreshold.isFinite() || profile.accelThreshold < 0.0) {
        reject("accelThreshold must be finite and >= 0, got ${profile.accelThreshold}")
    }
    requireUnitInterval(profile.qualityScore, "qualityScore")
    requireUnitInterval(profile.templateThreshold, "templateThreshold")
    requireUnitInterval(profile.minQualityScore, "minQualityScore")

    if (profile.dtwBand !in 1..TemplateMatcher.TEMPLATE_LENGTH) {
        reject("dtwBand must be 1..${TemplateMatcher.TEMPLATE_LENGTH}, got ${profile.dtwBand}")
    }
    if (profile.revision < 1) reject("revision must be >= 1, got ${profile.revision}")
    val parent = profile.parentRevision
    if (parent != null) {
        if (parent < 1) reject("parentRevision must be >= 1, got $parent")
        if (parent == profile.revision) reject("parentRevision equals revision ${profile.revision}")
    }
    if (profile.validatedSetCount < 0) reject("validatedSetCount must be >= 0, got ${profile.validatedSetCount}")
}

private fun requireUnitInterval(value: Double, field: String) {
    if (!value.isFinite() || value < 0.0 || value > 1.0) {
        throw ProfileValidationException("$field must be finite and within 0..1, got $value")
    }
}

private const val AXIS_NORM_EPSILON = 1e-9
private const val AXIS_NORM_MIN = 0.5
private const val AXIS_NORM_MAX = 2.0
private const val TEMPLATE_FLAT_EPSILON = 1e-12

/**
 * Plan §6.2.5: normalization happens on WRITE (unit axis stored), never as
 * a silent repair on read. Zero/non-finite axes pass through unchanged so
 * [validateProfile] rejects them with its precise message.
 */
internal fun CalibrationProfile.normalizedAxis(): CalibrationProfile {
    if (rotationAxis.size != AXIS_COMPONENTS || rotationAxis.any { !it.isFinite() }) return this
    val norm = sqrt(rotationAxis.sumOf { it * it })
    if (norm <= AXIS_NORM_EPSILON) return this
    return copy(rotationAxis = rotationAxis.map { it / norm })
}
