package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {

    fun roundTaka(amount: Double): Long {
        return Math.round(amount)
    }

    fun formatTaka(amount: Double): String {
        val rounded = Math.round(amount)
        return "৳ ${DistanceUtil.toBengaliDigits(rounded.toString())}"
    }

    fun formatTakaRange(min: Double, max: Double): String {
        val rMin = Math.round(min)
        val rMax = Math.round(max)
        return "৳ ${DistanceUtil.toBengaliDigits(rMin.toString())} - ৳ ${DistanceUtil.toBengaliDigits(rMax.toString())}"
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

    fun formatDateTimeBengali(timestamp: Long): String {
        val sdfDate = SimpleDateFormat("dd MMM, yyyy", Locale.ENGLISH)
        val sdfTime = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        val dateFormatted = sdfDate.format(Date(timestamp))
        val timeFormatted = sdfTime.format(Date(timestamp))
            .replace("AM", "AM")
            .replace("PM", "PM")

        val englishMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        val banglaMonths = listOf("জানু", "ফেব্রু", "মার্চ", "এপ্রিল", "মে", "জুন", "জুলাই", "আগস্ট", "সেপ্টে", "অক্টো", "নভে", "ডিসে")
        
        var dateResult = dateFormatted
        for (i in englishMonths.indices) {
            dateResult = dateResult.replace(englishMonths[i], banglaMonths[i])
        }
        return "${DistanceUtil.toBengaliDigits(dateResult)} • ${DistanceUtil.toBengaliDigits(timeFormatted)}"
    }

    fun formatTimeExact(timestamp: Long): String {
        val sdfTime = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
        return DistanceUtil.toBengaliDigits(sdfTime.format(Date(timestamp)))
    }

    fun formatTimeWithRelative(timestamp: Long): String {
        val relative = formatTimeAgo(timestamp)
        val exact = formatDateTimeBengali(timestamp)
        return "$relative ($exact)"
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
