package com.gerenciadordecontas.ui.rolls

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.domain.FruitMark
import com.gerenciadordecontas.domain.Roll
import com.gerenciadordecontas.domain.TradeValue
import com.gerenciadordecontas.ui.clockText
import com.gerenciadordecontas.ui.components.AppSheet
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.FilterBlock
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.components.popIn
import com.gerenciadordecontas.ui.dayTitle
import com.gerenciadordecontas.ui.theme.Palette
import com.gerenciadordecontas.ui.theme.color
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.launch

/** One roll, to correct what was said about it. Every choice closes the sheet and can be undone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RollSheet(
    roll: Roll,
    account: Account?,
    marks: Map<String, FruitMark>,
    today: LocalDate,
    onChoose: () -> Unit,
    onKept: (Boolean) -> Unit,
    onDelete: () -> Unit,
    onOpenFruit: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    AppSheet(onDismiss) { sheet ->
        fun closeAnd(action: () -> Unit) {
            scope.launch { sheet.hide() }.invokeOnCompletion {
                onDismiss()
                action()
            }
        }
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                Modifier.padding(bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                RollImage(roll, Modifier.size(84.dp).popIn(roll.id))
                Column {
                    Text(roll.fruit?.name ?: stringResource(R.string.which_fruit), style = MaterialTheme.typography.headlineSmall)
                    val day = dayTitle(roll.date(ZoneId.systemDefault()), today)
                    AccountAndTime(account, "$day, ${clockText(roll.at)}")
                    roll.fruit?.let { marks[it.id]?.value }?.let {
                        Text(TradeValue.compact(it), style = MaterialTheme.typography.titleMedium, color = Palette.Gold)
                    }
                }
            }
            if (roll.fruit != null) {
                Row(Modifier.selectableGroup().padding(bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterBlock(stringResource(R.string.kept), roll.kept, { if (!roll.kept) closeAnd { onKept(true) } }, color = Palette.Sea)
                    FilterBlock(stringResource(R.string.threw_away), !roll.kept, { if (roll.kept) closeAnd { onKept(false) } }, color = Palette.Danger)
                }
            }
            BlockButton(
                stringResource(if (roll.fruit == null) R.string.register_fruit else R.string.roll_correct),
                { closeAnd(onChoose) },
                Modifier.fillMaxWidth(),
                icon = if (roll.fruit == null) R.drawable.ic_fruit_fill else R.drawable.ic_edit,
            )
            if (roll.fruit != null) {
                SoftButton(stringResource(R.string.see_fruit), { closeAnd(onOpenFruit) }, Modifier.fillMaxWidth(), icon = R.drawable.ic_swords)
            }
            SoftButton(
                stringResource(R.string.roll_delete),
                { closeAnd(onDelete) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_delete,
                color = Palette.Danger,
            )
        }
    }
}
