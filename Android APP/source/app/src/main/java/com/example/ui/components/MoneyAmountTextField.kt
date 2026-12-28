package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.util.PersianNumberWords

/**
 * تبدیل نمایشی برای جداکردن سه‌رقمی مبالغ مالی با کاما و ارقام فارسی، بدون تغییر دادن رشته خام ذخیره شده.
 */
class ThousandsSeparatorVisualTransformation(
    private val usePersianDigits: Boolean = true
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val formatted = PersianNumberWords.formatGroupedDigits(original, usePersianDigits)

        val originalToTransformed = IntArray(original.length + 1)
        val transformedToOriginal = IntArray(formatted.length + 1)

        var origIdx = 0
        for (transIdx in formatted.indices) {
            transformedToOriginal[transIdx] = origIdx
            if (formatted[transIdx] != ',') {
                if (origIdx < original.length) {
                    originalToTransformed[origIdx] = transIdx
                    origIdx++
                }
            }
        }
        originalToTransformed[original.length] = formatted.length
        transformedToOriginal[formatted.length] = original.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return originalToTransformed[offset.coerceIn(0, original.length)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transformedToOriginal[offset.coerceIn(0, formatted.length)]
            }
        }
        return TransformedText(AnnotatedString(formatted), mapping)
    }
}

/**
 * فیلد ورودی مبلغ مالی با تفکیک سه‌رقمی زنده و نمایش حروفی مقدار به تومان در زیر فیلد.
 */
@Composable
fun MoneyAmountTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: @Composable (() -> Unit)?,
    modifier: Modifier = Modifier,
    placeholder: @Composable (() -> Unit)? = null,
    leadingIcon: @Composable (() -> Unit)? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    isError: Boolean = false,
    enabled: Boolean = true,
    allowNegative: Boolean = false,
    maxDigits: Int = 15,
    showZeroWords: Boolean = false,
    customErrorText: String? = null,
    shape: Shape = RoundedCornerShape(12.dp)
) {
    val visualTransformation = remember { ThousandsSeparatorVisualTransformation(usePersianDigits = true) }
    val sanitizedCurrent = remember(value, allowNegative, maxDigits) {
        PersianNumberWords.sanitizeAmountInput(value, allowNegative = allowNegative, maxDigits = maxDigits)
    }
    val numericValue = remember(sanitizedCurrent) {
        if (sanitizedCurrent.isEmpty() || sanitizedCurrent == "-") null
        else sanitizedCurrent.toLongOrNull()
    }
    val wordsText = remember(numericValue, showZeroWords) {
        when {
            numericValue == null -> null
            numericValue == 0L && !showZeroWords -> null
            else -> PersianNumberWords.toTomanWords(numericValue)
        }
    }

    OutlinedTextField(
        value = sanitizedCurrent,
        onValueChange = { incoming ->
            onValueChange(PersianNumberWords.sanitizeAmountInput(incoming, allowNegative = allowNegative, maxDigits = maxDigits))
        },
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        singleLine = true,
        enabled = enabled,
        isError = isError,
        shape = shape,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Number
        ),
        visualTransformation = visualTransformation,
        supportingText = if (customErrorText != null || wordsText != null) {
            {
                if (customErrorText != null) {
                    Text(
                        text = customErrorText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (wordsText != null) {
                    Text(
                        text = wordsText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = if (numericValue != null && numericValue < 0L) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
            }
        } else null,
        modifier = modifier.fillMaxWidth()
    )
}
