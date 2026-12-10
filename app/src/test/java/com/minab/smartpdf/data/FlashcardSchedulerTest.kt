package com.minab.smartpdf.data

import com.minab.smartpdf.domain.model.Flashcard
import com.minab.smartpdf.domain.model.FlashcardRating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardSchedulerTest {

    @Test
    fun sm2Scheduling_advancesAndResetsCorrectly() {
        val card = Flashcard(
            id = 1,
            documentUri = "content://doc/1",
            deckName = "Physics",
            front = "F = ?",
            back = "m * a",
            pageNumber = 3
        )
        val now = 1_000_000L
        val firstGood = FlashcardScheduler.scheduleNext(card, FlashcardRating.GOOD, now)
        assertEquals(1, firstGood.repetitions)
        assertEquals(1, firstGood.intervalDays)

        val secondGood = FlashcardScheduler.scheduleNext(firstGood, FlashcardRating.GOOD, now)
        assertEquals(2, secondGood.repetitions)
        assertEquals(6, secondGood.intervalDays)

        val again = FlashcardScheduler.scheduleNext(secondGood, FlashcardRating.AGAIN, now)
        assertEquals(0, again.repetitions)
        assertEquals(1, again.intervalDays)
    }

    @Test
    fun extractsCardsFromMarkdownAndExportsAnkiTsv() {
        val md = """
            **Q:** What is entropy?
            **A:** A measure of disorder or uncertainty.

            **Q:** Second law?
            **A:** Total entropy never decreases.
        """.trimIndent()

        val cards = FlashcardScheduler.extractCardsFromMarkdown(md, "uri://1", "Thermo 101", 12)
        assertEquals(2, cards.size)
        assertEquals("What is entropy?", cards[0].front)
        assertEquals("Total entropy never decreases.", cards[1].back)

        val tsv = FlashcardScheduler.exportAnkiTsv(cards)
        assertTrue(tsv.contains("What is entropy?\tA measure of disorder or uncertainty.\tThermo_101"))
    }
}
