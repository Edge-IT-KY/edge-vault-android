package com.x8bit.bitwarden.ui.tools.feature.send.addedit.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.bitwarden.core.data.util.toFormattedDateTimeStyle
import com.bitwarden.ui.platform.components.dropdown.BitwardenMultiSelectButton
import com.bitwarden.ui.platform.components.model.CardStyle
import com.bitwarden.ui.platform.composition.LocalClock
import com.bitwarden.ui.platform.resource.BitwardenString
import com.bitwarden.ui.util.Text
import com.bitwarden.ui.util.asText
import kotlinx.collections.immutable.toImmutableList
import java.time.Clock
import java.time.Instant
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * Displays UX for choosing deletion date of a send.
 *
 * @param deletionDate The deletion date that will be saved. The displayed selection is derived
 * from it, so that the two cannot disagree.
 * @param enforcedDeletionHours The deletion window enforced by the SendControls policy, or `null`
 * when no deletion date is enforced. When enforced, the matching option is selected and the button
 * is locked.
 * @param onDateSelect The callback for being notified of updates to the selected date.
 * @param isEnabled Whether the button is enabled.
 * @param modifier A [Modifier] that you can use to apply custom modifications to the composable.
 * @param clock The clock used for calculating the selected date.
 */
@Composable
fun AddEditSendDeletionDateChooser(
    deletionDate: Instant,
    enforcedDeletionHours: Int?,
    onDateSelect: (Instant) -> Unit,
    isEnabled: Boolean,
    modifier: Modifier = Modifier,
    clock: Clock = LocalClock.current,
) {
    val options = DeletionOption.entries.associateWith { it.text() }
    val enforcedOption = enforcedDeletionHours?.let { hours ->
        DeletionOption.entries.firstOrNull {
            it.offsetMillis == hours.hours.inWholeMilliseconds
        }
    }
    // The shortest option that covers the time left. This is deliberately not saved UI state: it
    // must be recalculated whenever the date changes or the screen is recreated.
    val dateOption = remember(deletionDate, clock) {
        val remainingMillis = deletionDate.toEpochMilli() - clock.instant().toEpochMilli()
        DeletionOption.entries.firstOrNull { it.offsetMillis >= remainingMillis }
    }
    // An enforced window without a matching option, or a date beyond every option, is shown as is.
    val selectedOption = if (enforcedDeletionHours == null) dateOption else enforcedOption
    val selectedText = selectedOption?.text
        ?: deletionDate
            .toFormattedDateTimeStyle(
                dateStyle = FormatStyle.MEDIUM,
                timeStyle = FormatStyle.SHORT,
                clock = clock,
            )
            .asText()
    BitwardenMultiSelectButton(
        label = stringResource(id = BitwardenString.deletion_date),
        isEnabled = isEnabled && enforcedDeletionHours == null,
        options = options.values.toImmutableList(),
        selectedOption = selectedText(),
        onOptionSelected = { selected ->
            val option = options.entries.first { it.value == selected }.key
            onDateSelect(
                clock.instant().plus(option.offsetMillis, ChronoUnit.MILLIS),
            )
        },
        supportingText = stringResource(
            id = enforcedDeletionHours
                ?.let { BitwardenString.this_date_is_enforced_by_your_organization }
                ?: BitwardenString.deletion_date_info,
        ),
        insets = PaddingValues(top = 6.dp, bottom = 4.dp),
        cardStyle = CardStyle.Full,
        modifier = modifier,
    )
}

private enum class DeletionOption(
    val text: Text,
    val offsetMillis: Long,
) {
    ONE_HOUR(
        text = BitwardenString.one_hour.asText(),
        offsetMillis = 1.hours.inWholeMilliseconds,
    ),
    ONE_DAY(
        text = BitwardenString.one_day.asText(),
        offsetMillis = 1.days.inWholeMilliseconds,
    ),
    TWO_DAYS(
        text = BitwardenString.two_days.asText(),
        offsetMillis = 2.days.inWholeMilliseconds,
    ),
    THREE_DAYS(
        text = BitwardenString.three_days.asText(),
        offsetMillis = 3.days.inWholeMilliseconds,
    ),
    SEVEN_DAYS(
        text = BitwardenString.seven_days.asText(),
        offsetMillis = 7.days.inWholeMilliseconds,
    ),
    FOURTEEN_DAYS(
        text = BitwardenString.fourteen_days.asText(),
        offsetMillis = 14.days.inWholeMilliseconds,
    ),
    THIRTY_DAYS(
        text = BitwardenString.thirty_days.asText(),
        offsetMillis = 30.days.inWholeMilliseconds,
    ),
}
