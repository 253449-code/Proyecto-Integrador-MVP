package com.upchiapas.misprestamos.features.loans.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.upchiapas.misprestamos.features.loans.domain.model.Loan
import com.upchiapas.misprestamos.features.loans.domain.model.LoanStatus
import com.upchiapas.misprestamos.ui.theme.StatusActiveColor
import com.upchiapas.misprestamos.ui.theme.StatusOverdueColor
import com.upchiapas.misprestamos.ui.theme.StatusReturnedColor

@Composable
fun LoanStatusBadge(
    status: LoanStatus,
    modifier: Modifier = Modifier
) {
    val (label, color) = when (status) {
        LoanStatus.ACTIVO -> "Activo" to StatusActiveColor
        LoanStatus.VENCIDO -> "Vencido" to StatusOverdueColor
        LoanStatus.DEVUELTO -> "Devuelto" to StatusReturnedColor
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun LoanCard(
    loan: Loan,
    counterpartLabel: String,
    counterpartName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = loan.status()
    val days = loan.daysRemaining()
    val dueText = when (status) {
        LoanStatus.DEVUELTO -> "Devuelto el ${loan.actualReturnDate}"
        LoanStatus.VENCIDO -> "Vencido hace ${-days} dia(s) (${loan.promisedReturnDate})"
        LoanStatus.ACTIVO -> if (days == 0L) {
            "Vence hoy (${loan.promisedReturnDate})"
        } else {
            "Vence en $days dia(s) (${loan.promisedReturnDate})"
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = loan.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                LoanStatusBadge(status = status)
            }

            if (loan.description.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = loan.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "$counterpartLabel: $counterpartName",
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = dueText,
                style = MaterialTheme.typography.labelMedium,
                color = if (status == LoanStatus.VENCIDO) StatusOverdueColor else Color.Unspecified
            )
        }
    }
}
