package com.kyovo.cents.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyovo.cents.R
import com.kyovo.cents.domain.model.AccountCurrency
import com.kyovo.cents.ui.budget.THRESHOLD_SLIDER_MAX_PERCENT
import com.kyovo.cents.ui.budget.THRESHOLD_SLIDER_MIN_PERCENT
import com.kyovo.cents.ui.budget.THRESHOLD_SLIDER_STEPS
import com.kyovo.cents.ui.home.AccountsPalette
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop

// Field building blocks shared by the bottom-sheet forms (new transaction, new account).

@Composable
internal fun AmountField(
    palette: AccountsPalette,
    value: String,
    onValueChange: (String) -> Unit,
    error: Boolean,
    currency: AccountCurrency,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester? = null,
    textSize: TextUnit = 32.sp,
)
{
    val amountLabel = stringResource(R.string.a11y_amount_field)
    val textState = rememberSyncedTextFieldState(value, onValueChange)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            state = textState,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(
                color = if (error) palette.error else palette.textPrimary,
                fontSize = textSize,
                fontWeight = FontWeight.Bold,
            ),
            cursorBrush = SolidColor(palette.textPrimary),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier
                .weight(1f)
                .semantics { contentDescription = amountLabel }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            decorator = TextFieldDecorator { innerField ->
                Box {
                    if (value.isEmpty())
                    {
                        Text(
                            text = if (currency.fractionDigits == 0) "0" else stringResource(R.string.transaction_form_amount_placeholder),
                            color = palette.textMuted,
                            fontSize = textSize,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    innerField()
                }
            },
        )
        Spacer(Modifier.width(8.dp))
        Text(text = currency.value.getSymbol(java.util.Locale.FRANCE), color = palette.textSecondary, fontSize = 24.sp, fontWeight = FontWeight.Medium)
    }
}

/** Same look as the transactions screen's search field, minus the icon. */
@Composable
internal fun FormTextField(
    palette: AccountsPalette,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardOptions: KeyboardOptions,
    singleLine: Boolean = true,
    focusRequester: FocusRequester? = null,
)
{
    val textState = rememberSyncedTextFieldState(value, onValueChange)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (value.isEmpty())
        {
            Text(text = placeholder, color = palette.textMuted, fontSize = 15.sp)
        }
        BasicTextField(
            state = textState,
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.Default,
            textStyle = TextStyle(color = palette.textPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(palette.textPrimary),
            keyboardOptions = keyboardOptions,
            modifier = Modifier
                .fillMaxWidth()
                // The placeholder is a separate Text: without this the field is read as nameless.
                .semantics { contentDescription = placeholder }
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
        )
    }
}

@Composable
internal fun SectionLabel(palette: AccountsPalette, text: String)
{
    Text(text = text, color = palette.textMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
}

@Composable
internal fun ErrorText(palette: AccountsPalette, text: String)
{
    // Polite live region: the error is announced when it appears, not only when the user swipes to it.
    Text(
        text = text,
        color = palette.error,
        fontSize = 12.sp,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** The secondary action of a form: outlined, so it is not mistaken for the one main action ([SubmitButton]). */
@Composable
internal fun OutlinedFormButton(palette: AccountsPalette, label: String, onClick: () -> Unit)
{
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(palette.primaryButtonBackground)
            .border(1.dp, palette.primaryButtonBorder, RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.primaryButtonContent,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun SubmitButton(palette: AccountsPalette, label: String, onClick: () -> Unit)
{
    // Filled with iconToneGreen like the selected chips: palette.primaryButtonBackground is an
    // outlined white button in light mode, too discreet for the form's one main action.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(palette.iconToneGreen)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = palette.heroOnCardPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * A [androidx.compose.foundation.text.input.TextFieldState] that follows [value] (the form's source of truth)
 * and reports each edit through [onValueChange]. When the form refuses or reshapes an edit, the field shows
 * what the form kept instead of what was typed.
 */
@Composable
internal fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): androidx.compose.foundation.text.input.TextFieldState
{
    val textState = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val tracker = remember { EditTracker(value) }
    // Bumped after every report so the effect below runs even when the form kept the same value.
    var reports by remember { mutableIntStateOf(0) }
    LaunchedEffect(textState)
    {
        snapshotFlow { textState.text.toString() }.drop(1).collect {
            tracker.sent++
            tracker.lastReported = it
            currentOnValueChange(it)
            reports++
        }
    }
    LaunchedEffect(value, reports)
    {
        // A newer edit has been reported since this composition: its own pass will settle the field, and
        // putting back an older value now would swallow what was just typed.
        if (reports != tracker.sent) return@LaunchedEffect
        val typed = textState.text.toString()
        // Typed but not reported yet: same reason.
        if (typed == value || typed != tracker.lastReported) return@LaunchedEffect
        textState.setTextAndPlaceCursorAtEnd(value)
    }
    return textState
}

/** What [rememberSyncedTextFieldState] knows of the edits reported so far. */
private class EditTracker(var lastReported: String)
{
    var sent: Int = 0
}

/** The threshold slider shared by the budget and project forms: [percent] snapped by the form to its steps. */
@Composable
internal fun ThresholdSlider(palette: AccountsPalette, label: String, percent: Int, onPercentChange: (Int) -> Unit)
{
    val sliderState = rememberSliderState(
        value = percent.toFloat(),
        steps = THRESHOLD_SLIDER_STEPS,
        trackRange = THRESHOLD_SLIDER_MIN_PERCENT.toFloat()..THRESHOLD_SLIDER_MAX_PERCENT.toFloat(),
    )
    sliderState.value = percent.toFloat()
    Slider(
        // The label above is a separate Text: name the slider with it.
        modifier = Modifier.semantics { contentDescription = label },
        state = sliderState,
        // The form snaps what the slider reports to its steps, so the thumb never rests between two.
        onValueChange = { onPercentChange(it.roundToInt()) },
        colors = SliderDefaults.colors(
            thumbColor = palette.iconToneGreen,
            activeTrackColor = palette.iconToneGreen,
            inactiveTrackColor = palette.divider,
            activeTickColor = palette.heroOnCardPrimary,
            inactiveTickColor = palette.textMuted,
        ),
    )
}
