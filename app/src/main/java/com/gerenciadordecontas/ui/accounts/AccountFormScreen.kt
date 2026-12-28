package com.gerenciadordecontas.ui.accounts

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.gerenciadordecontas.R
import com.gerenciadordecontas.data.AccountRepository
import com.gerenciadordecontas.domain.Account
import com.gerenciadordecontas.ui.components.AccountTile
import com.gerenciadordecontas.ui.components.BackBar
import com.gerenciadordecontas.ui.components.BlockButton
import com.gerenciadordecontas.ui.components.SoftButton
import com.gerenciadordecontas.ui.edgeToEdge
import com.gerenciadordecontas.ui.theme.CodeStyle
import com.gerenciadordecontas.ui.theme.Palette
import kotlinx.coroutines.launch

private const val MAX_NAME = 40

/** Creates an account, or edits [account] when there is one. */
@Composable
fun AccountFormScreen(
    account: Account?,
    nextColor: Int,
    readPassword: suspend (Long) -> AccountRepository.Password,
    save: suspend (id: Long?, name: String, password: String, notes: String, color: Int) -> Boolean,
    onClose: () -> Unit,
) {
    // Saveable: the user may go to the game to copy the name, and the system may close the app meanwhile.
    var name by rememberSaveable { mutableStateOf(account?.name.orEmpty()) }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordLoaded by rememberSaveable { mutableStateOf(account == null) }
    var notes by rememberSaveable { mutableStateOf(account?.notes.orEmpty()) }
    var color by rememberSaveable { mutableIntStateOf(account?.color ?: (nextColor % Palette.accounts.size)) }
    var error by rememberSaveable { mutableStateOf<Int?>(null) }
    var showPassword by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val nameFocus = remember { FocusRequester() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        if (account != null && !passwordLoaded) {
            password = (readPassword(account.id) as? AccountRepository.Password.Known)?.value.orEmpty()
            passwordLoaded = true
        }
        if (account == null && name.isEmpty()) nameFocus.requestFocus()
    }

    fun submit(another: Boolean) {
        if (saving || !passwordLoaded) return
        if (name.isBlank()) {
            error = R.string.error_name_empty
            nameFocus.requestFocus()
            return
        }
        saving = true
        scope.launch {
            val saved = save(account?.id, name, password, notes, color)
            saving = false
            when {
                !saved -> {
                    error = R.string.error_name_taken
                    nameFocus.requestFocus()
                }
                another -> {
                    name = ""
                    password = ""
                    notes = ""
                    color = (color + 1) % Palette.accounts.size
                    nameFocus.requestFocus()
                }
                else -> onClose()
            }
        }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        BackBar(
            title = stringResource(if (account == null) R.string.new_account else R.string.edit_account),
            onBack = onClose,
            icon = R.drawable.ic_close,
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            FormField(
                value = name,
                onValueChange = {
                    name = it.take(MAX_NAME)
                    error = null
                },
                label = stringResource(R.string.field_name),
                error = error?.let { stringResource(it) },
                keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Next),
                modifier = Modifier.focusRequester(nameFocus),
            )
            FormField(
                value = password,
                onValueChange = { password = it },
                label = stringResource(R.string.field_password),
                hint = stringResource(R.string.field_password_hint),
                transformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                keyboard = KeyboardOptions(autoCorrectEnabled = false, keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                actions = KeyboardActions(onDone = { submit(another = false) }),
                trailing = {
                    IconButton({ showPassword = !showPassword }) {
                        Icon(
                            painterResource(if (showPassword) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                            stringResource(if (showPassword) R.string.hide_password else R.string.show_password),
                            tint = Palette.Mist,
                        )
                    }
                },
            )
            FormField(
                value = notes,
                onValueChange = { notes = it },
                label = stringResource(R.string.field_notes),
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                singleLine = false,
            )
            ColorPicker(name, color, { color = it })
        }
        Column(
            Modifier.navigationBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BlockButton(
                stringResource(R.string.save_account),
                { submit(another = false) },
                Modifier.fillMaxWidth(),
                icon = R.drawable.ic_check,
            )
            if (account == null) {
                SoftButton(stringResource(R.string.save_and_add), { submit(another = true) }, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun FormField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    hint: String? = null,
    error: String? = null,
    singleLine: Boolean = true,
    transformation: VisualTransformation = VisualTransformation.None,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    actions: KeyboardActions = KeyboardActions.Default,
    trailing: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        supportingText = (error ?: hint)?.let { { Text(it, style = MaterialTheme.typography.bodySmall) } },
        isError = error != null,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 2,
        // The login fields use letters that cannot be mistaken for one another.
        textStyle = if (singleLine) CodeStyle else MaterialTheme.typography.bodyLarge,
        visualTransformation = transformation,
        keyboardOptions = keyboard,
        keyboardActions = actions,
        trailingIcon = trailing,
        shape = RoundedCornerShape(17.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = Palette.Hull,
            unfocusedContainerColor = Palette.Hull,
            errorContainerColor = Palette.Hull,
            focusedBorderColor = Palette.Gold,
            unfocusedBorderColor = Palette.Line,
            focusedLabelColor = Palette.Gold,
            unfocusedLabelColor = Palette.Mist,
            focusedSupportingTextColor = Palette.Mist,
            unfocusedSupportingTextColor = Palette.Mist,
            cursorColor = Palette.Gold,
        ),
    )
}

@Composable
private fun ColorPicker(name: String, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.field_color), style = MaterialTheme.typography.titleSmall, color = Palette.Mist)
        Row(
            Modifier.edgeToEdge().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Palette.accounts.forEachIndexed { index, color ->
                val chosen = index == selected
                val description = stringResource(R.string.color_option, index + 1)
                val scale by animateFloatAsState(if (chosen) 1f else 0.84f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "color")
                Box(
                    Modifier
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .border(if (chosen) 3.dp else 0.dp, if (chosen) color else Palette.Abyss.copy(alpha = 0f), RoundedCornerShape(17.dp))
                        .padding(5.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Palette.Hull)
                        .selectable(chosen, role = Role.RadioButton) { onSelect(index) }
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    AccountTile(name.ifBlank { "?" }, index, Modifier.fillMaxSize(), radius = 12.dp, textSize = 15)
                }
            }
        }
    }
}
