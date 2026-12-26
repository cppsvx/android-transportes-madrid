package com.vxmad.transport.transit.kit.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import com.vxmad.transport.core.designsystem.theme.Spacing
import com.vxmad.transport.transit.kit.R

/** Takes the focus the first time, but not when the user comes back to the results. */
@Composable
internal fun SearchField(
    query: TextFieldValue,
    onQueryChange: (TextFieldValue) -> Unit,
    onSearch: () -> Unit,
    onBack: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    var hadFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hadFocus) focusRequester.requestFocus()
        hadFocus = true
    }
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier
            .fillMaxWidth()
            .padding(Spacing.medium)
            .focusRequester(focusRequester),
        placeholder = { Text(text = stringResource(R.string.kit_search_hint)) },
        leadingIcon = {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.kit_ic_back), stringResource(R.string.kit_back))
            }
        },
        trailingIcon = if (query.text.isEmpty()) {
            null
        } else {
            { ClearButton(onClick = { onQueryChange(TextFieldValue()) }) }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions {
            onSearch()
            keyboard?.hide()
        },
        singleLine = true,
    )
}

@Composable
private fun ClearButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(painterResource(R.drawable.kit_ic_close), stringResource(R.string.kit_search_clear))
    }
}
