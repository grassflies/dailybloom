package com.example.dailybloom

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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.dailybloom.ui.theme.*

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
    val completionRate = if (totalCount == 0) 0 else (checkedCount * 100 / totalCount)

    var showAddModal by remember { mutableStateOf(false) }
    var showManageModal by remember { mutableStateOf(false) }

    if (showAddModal) {
        AddHabitModal(
            onDismiss = { showAddModal = false },
            appViewModel = appViewModel
        )
    }

    if (showManageModal) {
        ManageHabitsModal(
            onDismiss = { showManageModal = false },
            appViewModel = appViewModel
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddModal = true },
                containerColor = Green,
                contentColor = Color.White,
                shape = CircleShape,
                modifier = Modifier.size(56.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = "습관 추가",
                    modifier = Modifier.size(24.dp)
                )
            }
        },
        bottomBar = {
            BottomNavBar(
                currentRoute = currentRoute,
                navActions = navActions
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(GradientStart, BackgroundLight)
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(top = 32.dp, bottom = 24.dp)
            ) {
                TodayHeader(onSettingsClick = { showManageModal = true })
                Spacer(Modifier.height(24.dp))
                TodayProgressCard(
                    checkedCount = checkedCount,
                    totalCount = totalCount,
                    completionRate = completionRate
                )
                Spacer(Modifier.height(24.dp))
                entries?.forEach { entry ->
                    val habit = habits?.find { it.id == entry.habitId }
                    val isChecked = checkedStates[entry.habitId] ?: false
                    if (habit != null) {
                        TodayHabitItem(
                            habit = habit,
                            isChecked = isChecked,
                            onToggle = {
                                checkedStates[habit.id] = !isChecked
                                appViewModel.toggleEntry(entry.id, !isChecked)
                            }
                        )
                        Spacer(Modifier.height(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayHeader(onSettingsClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "오늘의 습관",
                fontSize = 24.sp,
                color = ForegroundDark
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "오늘 완료한 내용은 캘린더, 성장, 리포트 탭에 바로 반영돼요",
                fontSize = 14.sp,
                fontWeight = FontWeight.Normal,
                color = MutedForeground
            )
        }
        Spacer(Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, BorderGreenMuted, RoundedCornerShape(16.dp))
                .clickable { onSettingsClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Settings,
                contentDescription = "습관 관리",
                tint = MutedForeground,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TodayProgressCard(
    checkedCount: Int,
    totalCount: Int,
    completionRate: Int
) {
    val progress = if (totalCount == 0) 0f else checkedCount.toFloat() / totalCount

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, Green.copy(alpha = 0.1f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "오늘 진행도",
                        fontSize = 14.sp,
                        color = MutedForeground
                    )
                    Text(
                        text = "$checkedCount/$totalCount",
                        fontSize = 30.sp,
                        color = ForegroundDark
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "완료율",
                        fontSize = 14.sp,
                        color = MutedForeground
                    )
                    Text(
                        text = "$completionRate%",
                        fontSize = 24.sp,
                        color = ForegroundDark
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(CircleShape)
                    .background(ProgressTrack)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(Green)
                )
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MiniStatTile(
                    label = "누적 완료",
                    value = "${checkedCount}회",
                    modifier = Modifier.weight(1f)
                )
                MiniStatTile(
                    label = "100% 달성일",
                    value = "0일",
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun MiniStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceGreenTint)
            .padding(16.dp)
    ) {
        Column {
            Text(
                text = label,
                fontSize = 12.sp,
                color = MutedForeground
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                fontSize = 20.sp,
                color = ForegroundDark
            )
        }
    }
}

@Composable
private fun TodayHabitItem(
    habit: Habit,
    isChecked: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, Green.copy(alpha = 0.1f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (isChecked) Green else Color.Transparent)
                    .border(
                        width = 2.dp,
                        color = if (isChecked) Green else CheckCircleInactive,
                        shape = CircleShape
                    )
                    .clickable { onToggle() },
                contentAlignment = Alignment.Center
            ) {
                if (isChecked) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = habit.name,
                    fontSize = 16.sp,
                    color = ForegroundDark
                )
                if (!habit.description.isNullOrBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = habit.description,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        color = MutedForeground
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isChecked) ProgressTrack else Green
                        )
                        .clickable { onToggle() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (isChecked) "완료 취소" else "완료하기",
                        fontSize = 14.sp,
                        color = if (isChecked) Green else Color.White
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun ChecklistScreenPreview() {
    DailyBloomTheme { ChecklistScreen("", BottomNavActions({}, {}, {}, {}, {}), viewModel()) }
}
