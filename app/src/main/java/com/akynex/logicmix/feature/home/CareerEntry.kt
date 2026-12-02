package com.akynex.logicmix.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import com.akynex.logicmix.R
import com.akynex.logicmix.core.balance.Assignment
import com.akynex.logicmix.core.balance.PuzzleAssignments
import com.akynex.logicmix.core.designsystem.LogicMixScreen
import com.akynex.logicmix.core.designsystem.LogicMixTokens
import com.akynex.logicmix.domain.content.GameCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

/** Доступ навигации к единому подбору заданий (Career). */
@HiltViewModel
class CareerEntryViewModel @Inject constructor(val assignments: PuzzleAssignments) : ViewModel()

/**
 * Точка входа Career: спрашивает у PuzzleSelectionEngine текущее (или следующее) задание и открывает экран его категории.
 * Если подходящего контента нет, показывает сообщение без каких-либо изменений прогресса, жизней и XP.
 */
@Composable
fun CareerEntryRoute(
    onOpen: (GameCategory) -> Unit,
    onChooseCategories: () -> Unit,
    onBack: () -> Unit,
    viewModel: CareerEntryViewModel = hiltViewModel(),
) {
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        when (val a = viewModel.assignments.career()) {
            is Assignment.Puzzle -> onOpen(a.category)
            Assignment.NoCategories -> result = "categories"
            Assignment.NoContent -> result = "content"
        }
    }
    val message = when (result) {
        "categories" -> R.string.career_no_categories
        "content" -> R.string.career_no_content
        else -> return LogicMixScreen {}
    }
    LogicMixScreen {
        Column(
            Modifier.fillMaxSize().padding(LogicMixTokens.spacingL),
            verticalArrangement = Arrangement.spacedBy(LogicMixTokens.spacing, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(message), style = LogicMixTokens.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, textAlign = TextAlign.Center)
            Button(onChooseCategories, Modifier.fillMaxWidth()) { Text(stringResource(R.string.arcade_edit)) }
            OutlinedButton(onBack, Modifier.fillMaxWidth()) { Text(stringResource(R.string.arcade_exit)) }
        }
    }
}
