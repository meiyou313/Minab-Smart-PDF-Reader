package com.minab.smartpdf.ui.screens.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minab.smartpdf.data.FlashcardScheduler
import com.minab.smartpdf.data.local.FlashcardDao
import com.minab.smartpdf.data.local.FlashcardEntity
import com.minab.smartpdf.data.local.toEntity
import com.minab.smartpdf.domain.model.Flashcard
import com.minab.smartpdf.domain.model.FlashcardRating
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FlashcardsUiState(
    val allCards: List<Flashcard> = emptyList(),
    val dueCards: List<Flashcard> = emptyList(),
    val isFlipped: Boolean = false
)

@HiltViewModel
class FlashcardsViewModel @Inject constructor(
    private val flashcardDao: FlashcardDao
) : ViewModel() {

    private val flippedFlow = MutableStateFlow(false)

    val uiState: StateFlow<FlashcardsUiState> = combine(
        flashcardDao.observeAll(),
        flippedFlow
    ) { entities: List<FlashcardEntity>, flipped: Boolean ->
        val now = System.currentTimeMillis()
        val all = entities.map { it.toDomain() }
        val due = all.filter { it.nextReviewAt <= now }
        FlashcardsUiState(allCards = all, dueCards = due, isFlipped = flipped)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FlashcardsUiState())

    fun toggleFlip() {
        flippedFlow.value = !flippedFlow.value
    }

    fun rateCurrentCard(card: Flashcard, rating: FlashcardRating) {
        viewModelScope.launch {
            val updated = FlashcardScheduler.scheduleNext(card, rating)
            flashcardDao.upsert(updated.toEntity())
            flippedFlow.value = false
        }
    }

    fun addManualCard(deck: String, front: String, back: String) {
        if (front.isBlank() || back.isBlank()) return
        viewModelScope.launch {
            flashcardDao.upsert(
                Flashcard(
                    documentUri = "",
                    deckName = deck.ifBlank { "General" },
                    front = front.trim(),
                    back = back.trim(),
                    pageNumber = 1
                ).toEntity()
            )
        }
    }

    fun deleteCard(id: Long) {
        viewModelScope.launch { flashcardDao.deleteById(id) }
    }

    fun exportAnkiTsv(): String = FlashcardScheduler.exportAnkiTsv(uiState.value.allCards)
}
