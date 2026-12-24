package com.github.aw00987.tokyosandwich.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter

/** Hours and minutes in the device's 12 or 24 hour setting, written as the widget's clock writes them. */
@Composable
fun clockFormat(): DateTimeFormatter =
    DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(LocalContext.current)) "H:mm" else "h:mm")
