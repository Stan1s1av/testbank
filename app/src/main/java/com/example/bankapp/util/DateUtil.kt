package com.example.bankapp.util

import java.text.SimpleDateFormat
import java.util.*

fun getCurrentDateTime(): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
    return sdf.format(Date())
}
