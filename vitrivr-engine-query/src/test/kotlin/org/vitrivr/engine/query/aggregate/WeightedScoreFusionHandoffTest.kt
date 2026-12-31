package org.vitrivr.engine.query.aggregate

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.vitrivr.engine.core.model.retrievable.Retrievable
import org.vitrivr.engine.core.model.retrievable.Retrieved
import org.vitrivr.engine.core.model.retrievable.attributes.ScoreAttribute
import org.vitrivr.engine.core.operators.Operator
import java.util.UUID

/** Existing fusion contract for the backend handoff.
 * @author Vajihe Ansari
 * @version 1.0.0
 */
class WeightedScoreFusionHandoffTest {
    @Test
    fun `existing normalized p1 fusion combines matching feature IDs`() = runBlocking {
        fun input(score: Double) = object : Operator.Nullary<Retrievable> {
            override val name = "fixture"
            override fun toFlow(scope: CoroutineScope) = flowOf<Retrievable>(
                Retrieved(UUID(0, 1), "SOURCE:IMAGE", attributes = setOf(ScoreAttribute.Unbound(score))))
        }
        val result = WeightedScoreFusion(listOf(input(0.8), input(0.4)), listOf(0.75, 0.25), 1.0, true, "fusion")
            .toFlow(this).toList().single()
        assertEquals(0.7, result.filteredAttribute(ScoreAttribute::class.java)!!.score, 1e-12)
    }
}
