package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun formatTaka(amount: Double): String {
        val intVal = amount.toInt()
        val numStr = if (amount == intVal.toDouble()) {
            intVal.toString()
        } else {
            String.format(Locale.US, "%.2f", amount)
        }
        return "৳ ${DistanceUtil.toBengaliDigits(numStr)}"
    }

    fun formatTakaRange(min: Double, max: Double): String {
        return "৳ ${DistanceUtil.toBengaliDigits(min.toInt().toString())} - ৳ ${DistanceUtil.toBengaliDigits(max.toInt().toString())}"
    }

    fun formatDateBengali(timestamp: Long): String {
        val sdf = SimpleDateFormat("dd MMM, yyyy", Locale.ENGLISH)
        val formatted = sdf.format(Date(timestamp))
        val englishMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val banglaMonths = listOf("জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
        
        var result = formatted
        for (i in englishMonths.indices) {
            result = result.replace(englishMonths[i], banglaMonths[i])
        }
        return DistanceUtil.toBengaliDigits(result)
    }

    fun formatTimeAgo(timestamp: Long): String {
        val diff = System.currentTimeMillis() - timestamp
        val minutes = diff / (1000 * 60)
        val hours = diff / (1000 * 60 * 60)
        val days = diff / (1000 * 60 * 60 * 24)

        return when {
            minutes < 1 -> "এইমাত্র"
            minutes < 60 -> "${DistanceUtil.toBengaliDigits(minutes.toString())} মিনিট আগে"
            hours < 24 -> "${DistanceUtil.toBengaliDigits(hours.toString())} ঘণ্টা আগে"
            days < 7 -> "${DistanceUtil.toBengaliDigits(days.toString())} দিন আগে"
            else -> formatDateBengali(timestamp)
        }
    }
}
