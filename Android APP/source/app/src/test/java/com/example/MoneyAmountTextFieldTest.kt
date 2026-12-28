package com.example

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.components.MoneyAmountTextField
import com.example.ui.theme.MyApplicationTheme
import com.example.util.PersianNumberWords
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MoneyAmountTextFieldTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun persianNumberWords_formatsGroupedDigitsAndTomanWordsAccurately() {
        assertEquals("صفر تومان", PersianNumberWords.toTomanWords(0L))
        assertEquals("پانصد تومان", PersianNumberWords.toTomanWords(500L))
        assertEquals("دویست و پنجاه هزار تومان", PersianNumberWords.toTomanWords(250_000L))
        assertEquals("یک میلیون و پانصد هزار تومان", PersianNumberWords.toTomanWords(1_500_000L))
        assertEquals("دوازده میلیون و سیصد و چهل و پنج هزار و ششصد تومان", PersianNumberWords.toTomanWords(12_345_600L))
        assertEquals("منفی پانصد هزار تومان", PersianNumberWords.toTomanWords(-500_000L))

        assertEquals("۱,۵۰۰,۰۰۰", PersianNumberWords.formatGroupedDigits("1500000"))
        assertEquals("-۲۵۰,۰۰۰", PersianNumberWords.formatGroupedDigits("-250000"))
        assertEquals("1500000", PersianNumberWords.sanitizeAmountInput("۱,۵۰۰,۰۰۰"))
        assertEquals("-250000", PersianNumberWords.sanitizeAmountInput("-۲۵۰,۰۰۰", allowNegative = true))
    }

    @Test
    fun moneyAmountTextField_displaysSeparatorsAndLiveTomanWordsWhileKeepingRawDigits() {
        var rawValue by mutableStateOf("")
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MyApplicationTheme {
                    MoneyAmountTextField(
                        value = rawValue,
                        onValueChange = { rawValue = it },
                        label = { Text("مبلغ (تومان)") },
                        modifier = Modifier.testTag("test_money_field")
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_money_field").performTextInput("1500000")
        assertEquals("1500000", rawValue)
        composeRule.onNodeWithText("۱,۵۰۰,۰۰۰", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("یک میلیون و پانصد هزار تومان").assertIsDisplayed()
    }
}
