package com.upchiapas.misprestamos.features.extensions.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.upchiapas.misprestamos.features.extensions.domain.model.ExtensionStatus
import com.upchiapas.misprestamos.features.extensions.domain.model.LoanExtension
import com.upchiapas.misprestamos.ui.theme.StatusActiveColor
import com.upchiapas.misprestamos.ui.theme.StatusOverdueColor
import com.upchiapas.misprestamos.ui.theme.TertiaryLight

@Composable
fun ExtensionCard(
    extension: LoanExtension,
    canRespond: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (statusLabel, statusColor) = when (extension.status) {
        ExtensionStatus.PENDIENTE -> "Pendiente" to TertiaryLight
        ExtensionStatus.APROBADA -> "Aprobada" to StatusActiveColor
        ExtensionStatus.RECHAZADA -> "Rechazada" to StatusOverdueColor
    }

    Card(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = extension.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (extension.requesterName.isNotBlank()) {
                Text(
                    text = "Solicitante: ${extension.requesterName}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = "Nueva fecha solicitada: ${extension.requestedDate}",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = "Motivo: ${extension.reason}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            extension.responseNote?.takeIf { it.isNotBlank() }?.let { note ->
                Text(
                    text = "Respuesta: $note",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (canRespond && extension.status == ExtensionStatus.PENDIENTE) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Rechazar")
                    }
                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Aprobar")
                    }
                }
            }
        }
    }
}
