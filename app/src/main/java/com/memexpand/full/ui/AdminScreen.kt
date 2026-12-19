package com.memexpand.full.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shown when the app does not have Device Admin rights yet. The system dialog is
 * requested automatically on first launch; this page explains why and offers a retry.
 */
@Composable
fun AdminScreen(
    activating: Boolean,
    errorMessage: String?,
    onActivate: () -> Unit
) {
    val c = MiTheme.colors
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        Spacer(Modifier.height(28.dp))
        Column(Modifier.fillMaxWidth()) {
            Text(
                text = "设备管理器",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "首次使用需激活系统管理员权限：用于扫描扩容，并在桌面上保护本应用不被直接卸载",
                fontSize = 14.sp,
                color = c.textSecondary,
                lineHeight = 20.sp
            )
        }

        Spacer(Modifier.height(36.dp))
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(148.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(c.accent.copy(alpha = 0.22f), c.accent.copy(alpha = 0.05f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(c.accentBright, c.accent))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(50.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(30.dp))
        MiCard(verticalPadding = 18.dp) {
            Text(
                text = "权限用途",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = c.text
            )
            Spacer(Modifier.height(16.dp))
            PermissionRow(
                icon = Icons.Rounded.Radar,
                tint = c.accent,
                bg = c.accentSoft,
                title = "扫描存储空间",
                desc = "读取手机剩余可用内存，评估可扩容空间"
            )
            Spacer(Modifier.height(14.dp))
            PermissionRow(
                icon = Icons.Rounded.Bolt,
                tint = c.orange,
                bg = c.orangeSoft,
                title = "扩容至 100%",
                desc = "将剩余空间写入本应用数据，实时统计进度"
            )
            Spacer(Modifier.height(14.dp))
            PermissionRow(
                icon = Icons.Rounded.Lock,
                tint = c.green,
                bg = c.greenSoft,
                title = "卸载保护",
                desc = "激活后桌面与设置中都无法直接卸载本应用"
            )
            Spacer(Modifier.height(14.dp))
            PermissionRow(
                icon = Icons.Rounded.VerifiedUser,
                tint = c.accent,
                bg = c.accentSoft,
                title = "安全可控",
                desc = "随时可在应用内关闭卸载保护并卸载"
            )
        }

        Spacer(Modifier.height(28.dp))
        MiPrimaryButton(
            text = if (activating) "正在激活…" else "激活设备管理器",
            onClick = onActivate,
            loading = activating,
            enabled = true
        )
        if (!errorMessage.isNullOrEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = errorMessage,
                fontSize = 12.5.sp,
                color = c.red,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "激活后桌面将无法直接卸载本应用；如需卸载，可在应用内「设置 › 卸载保护」中解除",
            fontSize = 12.sp,
            color = c.textTertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    tint: Color,
    bg: Color,
    title: String,
    desc: String
) {
    val c = MiTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon = icon, tint = tint, bg = bg, size = 42.dp, iconSize = 22.dp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.text)
            Spacer(Modifier.height(2.dp))
            Text(text = desc, fontSize = 12.5.sp, color = c.textSecondary)
        }
    }
}