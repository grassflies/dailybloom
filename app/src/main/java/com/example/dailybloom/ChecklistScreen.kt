package com.example.dailybloom

import android.annotation.SuppressLint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.*
import androidx.compose.material3.SegmentedButtonDefaults.Icon
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.dailybloom.ui.theme.DailyBloomTheme
import com.example.dailybloom.ui.theme.Dimens
import kotlinx.coroutines.launch

private val PrimaryGreen    = Color(0xFF4CAF6E)

@Composable
fun ChecklistScreen(
    currentRoute: String,
    navActions: BottomNavActions,
    appViewModel: AppViewModel
) {
    val habits by appViewModel.habits.collectAsState()
    val entries by appViewModel.entries.collectAsState()
    val checkedStates = remember(entries) {
        mutableStateMapOf<Int, Boolean>().apply {
            entries?.forEach { put(it.habitId, it.checked) }
        }
    }
    val totalCount = entries?.size ?: 0
    val checkedCount = checkedStates.values.count { it }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            BottomNavBar(
                currentRoute = currentRoute,
                navActions = navActions
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.Large)
        ) {
            Spacer(Modifier.height(Dimens.Medium))
            ChecklistHeader(
                onSettingsClick = { /* TODO */ },
                onAddClick = { /* TODO */ }
            )
            Spacer(Modifier.height(Dimens.Medium))
            ProgressCard(checkedCount = checkedCount, totalCount = totalCount)
            Spacer(Modifier.height(Dimens.Medium))
            HabitList(
                habits = habits,
                entries = entries,
                checkedStates = checkedStates,
                onToggle = { entryId, habitId, isChecked ->
                    checkedStates[habitId] = !isChecked
                    appViewModel.toggleEntry(entryId, !isChecked)
                }
            )
        }
    }
}

@Composable
private fun ChecklistHeader(
    onSettingsClick: () -> Unit,
    onAddClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column {
            Text(
                text = "오늘의 리스트",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "오늘 해야 할 일들을 체크하세요!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.weight(1f))
        SmallFloatingActionButton(
            onClick = onSettingsClick,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.primary,
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings"
            )
        }
        Spacer(Modifier.width(Dimens.Small))
        SmallFloatingActionButton(
            onClick = onAddClick,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = CircleShape
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add"
            )
        }
    }
}

@Composable
private fun ProgressCard(checkedCount: Int, totalCount: Int) {
    val progress = if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardCornerRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.Medium)
        ) {
            Text(
                text = "오늘의 진행률",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            )
            Spacer(Modifier.height(Dimens.ExtraSmall))
            Text(
                text = "$checkedCount / $totalCount",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.height(Dimens.Medium))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = MaterialTheme.colorScheme.onPrimary,
                trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f)
            )
        }
    }
}

@Composable
private fun HabitList(
    habits: List<Habit>?,
    entries: List<ChecklistEntry>?,
    checkedStates: MutableMap<Int, Boolean>,
    onToggle: (entryId: Int, habitId: Int, isChecked: Boolean) -> Unit
) {
    entries?.forEach { entry ->
        val habit = habits?.find { it.id == entry.habitId }
        val isChecked = checkedStates[entry.habitId] ?: false

        if (habit != null) {
            HabitItem(
                label = habit.name,
                isChecked = isChecked,
                onToggle = { onToggle(entry.id, entry.habitId, isChecked) }
            )
            Spacer(Modifier.height(Dimens.Small))
        }
    }
}

@Composable
private fun HabitItem(
    label: String,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.CardCornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = if (isChecked)
                MaterialTheme.colorScheme.tertiary
            else
                MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .padding(horizontal = Dimens.Medium, vertical = Dimens.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.Medium)
        ) {
            Box(
                modifier = Modifier
                    .size(Dimens.ToggleButtonSize)
                    .clip(CircleShape)
                    .clickable { onToggle() }
                    .background(
                        if (isChecked)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.surface
                    )
                    .border(
                        width = 2.dp,
                        color = if (isChecked)
                            MaterialTheme.colorScheme.secondary
                        else
                            MaterialTheme.colorScheme.outline,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isChecked) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(Dimens.ToggleButtonSize*0.8f)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge,
                color = if (isChecked)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isChecked) FontWeight.Medium else FontWeight.Normal,
                textDecoration = if (isChecked)
                    androidx.compose.ui.text.style.TextDecoration.LineThrough
                else
                    null
            )
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ChecklistScreenPreview() {
    DailyBloomTheme { ChecklistScreen("", BottomNavActions({}, {}, {}, {}, {}), viewModel()) }
}
