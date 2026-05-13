package com.example.dailybloom

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.dailybloom.ui.theme.Dimens

@Composable
private fun BottomNavMainItem(imageVector: ImageVector, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(Dimens.IconSizeLarge)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(Dimens.IconSize)
        )
    }
}

@Composable
private fun BottomNavItem(
    imageVector: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .padding(horizontal = Dimens.Small)
            .clickable { onClick() }
    ) {
        Icon(
            imageVector = imageVector,
            contentDescription = null,
            tint = if (isSelected)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(Dimens.IconSizeSmall)
        )
        Spacer(Modifier.height(Dimens.ExtraSmall))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSelected)
                MaterialTheme.colorScheme.primary
            else
                MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun BottomNavBar(currentRoute: String?, navActions: BottomNavActions) {
    Surface(
        shadowElevation = Dimens.Small,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(Dimens.Small),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            BottomNavItem(
                imageVector = Icons.AutoMirrored.Outlined.Chat,
                label = "AI 채팅",
                isSelected = currentRoute == Screen.BloomAIChatScreen.route,
                onClick = { navActions.onNavigateToChat() }
            )
            BottomNavItem(
                imageVector = Icons.Outlined.CalendarMonth,
                label = "캘린더",
                isSelected = currentRoute == Screen.BloomCalendarScreen.route,
                onClick = { navActions.onNavigateToCalendar() }
            )
            BottomNavMainItem(
                imageVector = Icons.Filled.Eco,
                onClick = { navActions.onNavigateToMain() }
            )
            BottomNavItem(
                imageVector = Icons.AutoMirrored.Outlined.FormatListBulleted,
                label = "리스트",
                isSelected = currentRoute == Screen.BloomChecklistScreen.route,
                onClick = { navActions.onNavigateToChecklist() }
            )
            BottomNavItem(
                imageVector = Icons.Outlined.BarChart,
                label = "리포트",
                isSelected = currentRoute == Screen.BloomReportScreen.route,
                onClick = { navActions.onNavigateToReport() }
            )
        }
    }
}
