package de.nicolasmahn.momentum.feature.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import de.nicolasmahn.momentum.R
import de.nicolasmahn.momentum.core.ui.MomentumTextField

@Composable
internal fun SettingsSearchField(query: String, onChange: (String) -> Unit, inSidebar: Boolean = false) {
    val field = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    // Moving the header detaches the focus node. Remember whether the keyboard was wanted
    // before that happens, including when Search was already pressed to dismiss it.
    var focused by remember { mutableStateOf(query.isEmpty()) }
    val requestFocus = remember(inSidebar) { focused }
    MomentumTextField(
        value = query,
        onValueChange = onChange,
        label = stringResource(R.string.settings_search),
        error = null,
        modifier = Modifier.fillMaxWidth().focusRequester(field).onFocusChanged { focused = it.isFocused },
        testTag = "settings_query",
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onChange(""); field.requestFocus() },
                    modifier = Modifier.testTag("settings_search_clear"),
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.settings_search_clear))
                }
            }
        },
    )
    LaunchedEffect(inSidebar) { if (requestFocus) field.requestFocus() }
}
