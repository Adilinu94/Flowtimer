package com.flowtimer.app.data

import com.flowtimer.app.data.db.Seeder
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Parses a representative slice of the generated exercises.json (org.json on the JVM). */
class SeederTest {

    private val sample = """
        [
          {"id":"0032","name":"Barbell Deadlift","muscle":"Legs","equipment":"Barbell",
           "level":"Advanced","target":"Glutes","secondaryMuscles":"Hamstrings, Lower Back",
           "reps":"10","mediaId":"aQaTFAZ","hasGif":false,
           "cues":["Stand with the bar over mid-foot.","Hinge and grip just outside the legs.","Brace and push the floor away."]},
          {"id":"x","name":"Odd Case","muscle":"Core","equipment":"Cable",
           "level":"Beginner","target":"Abs","secondaryMuscles":"","reps":"12",
           "mediaId":null,"hasGif":true,"cues":[]}
        ]
    """.trimIndent()

    @Test fun parses_fields_and_cues() {
        val out = Seeder.parse(sample)
        assertThat(out).hasSize(2)
        val deadlift = out[0]
        assertThat(deadlift.id).isEqualTo("0032")
        assertThat(deadlift.name).isEqualTo("Barbell Deadlift")
        assertThat(deadlift.muscle).isEqualTo("Legs")
        assertThat(deadlift.level).isEqualTo("Advanced")
        assertThat(deadlift.mediaId).isEqualTo("aQaTFAZ")
        assertThat(deadlift.hasGif).isFalse()
        assertThat(deadlift.cues).isEqualTo(
            "Stand with the bar over mid-foot.||Hinge and grip just outside the legs.||Brace and push the floor away.",
        )
    }

    @Test fun blank_media_id_becomes_null_and_empty_cues_stay_empty() {
        val odd = Seeder.parse(sample)[1]
        assertThat(odd.mediaId).isNull()
        assertThat(odd.cues).isEmpty()
        assertThat(odd.hasGif).isTrue()
    }
}
