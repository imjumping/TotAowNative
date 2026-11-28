package com.totaow.nativeclient.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.totaow.nativeclient.data.model.BackupStatus

/** 每条数据右侧的状态胶囊。 */
@Composable
fun BackupStatusPill(status: BackupStatus, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val label: String
    val container: Color
    val contentColor: Color
    when (status) {
        BackupStatus.PENDING -> {
            label = "待备份"
            container = scheme.surfaceContainerHighest
            contentColor = scheme.onSurfaceVariant
        }

        BackupStatus.UPLOADING -> {
            label = "上传中"
            container = scheme.tertiaryContainer
            contentColor = scheme.onTertiaryContainer
        }

        BackupStatus.DONE -> {
            label = "已备份"
            container = scheme.secondaryContainer
            contentColor = scheme.onSecondaryContainer
        }

        BackupStatus.FAILED -> {
            label = "失败"
            container = scheme.errorContainer
            contentColor = scheme.onErrorContainer
        }
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = container,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(contentColor, CircleShape)
            )
            Spacer(Modifier.width(5.dp))
            Text(text = label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
