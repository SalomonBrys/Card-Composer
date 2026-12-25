package fr.sb.card_composer.widget

import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** A single line text field that signals when its content is not valid. */
@Composable
internal fun ValidatedTextField(
    label: String,
    value: String,
    isValid: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        isError = !isValid,
        singleLine = true,
        modifier = modifier,
    )
}
