package com.flowtap.app.engine

import android.util.Base64
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.*

object MathTextHandlers {
    private fun num(raw: String): Double? = raw.replace(Regex("[^0-9.\\-]"), "").toDoubleOrNull()

    private fun fmt(v: Double): String {
        if (v.isNaN() || v.isInfinite()) return "Error"
        return if (abs(v - v.roundToLong()) < 1e-6) v.roundToLong().toString()
        else String.format(Locale.US, "%.2f", v)
    }

    fun handle(type: String, pill: (String) -> String, vars: MutableMap<String, String>): Pair<Boolean, String>? {
        return when (type) {
            "RANDOM_NUMBER" -> {
                val min = num(pill("min"))?.toInt() ?: 1
                val max = num(pill("max"))?.toInt() ?: 100
                val lo = min(min, max)
                val hi = max(min, max)
                val res = (lo..hi).random().toString()
                vars["[Result]"] = res
                true to "Random ($lo..$hi) → $res"
            }

            "RANDOM_CHOICE" -> {
                val items = pill("list").split(",").map { it.trim() }.filter { it.isNotEmpty() }
                if (items.isEmpty()) false to "Provide comma-separated items"
                else {
                    val picked = items.random()
                    vars["[Result]"] = picked
                    true to "Picked: $picked"
                }
            }

            "MATH_CALC" -> {
                val a = num(pill("a"))
                val b = num(pill("b"))
                val op = pill("op").trim()
                if (a == null || b == null) return false to "Need numeric values"
                val calc = when (op) {
                    "+" -> a + b
                    "-" -> a - b
                    "×", "*" -> a * b
                    "÷", "/" -> if (b != 0.0) a / b else Double.NaN
                    "% of" -> (a * b) / 100.0
                    "^" -> a.pow(b)
                    else -> a + b
                }
                val out = fmt(calc)
                vars["[Result]"] = out
                true to "$a $op $b = $out"
            }

            "MATH_ROUND" -> {
                val v = num(pill("val")) ?: return false to "Invalid number"
                val fn = pill("fn")
                val res = when {
                    fn.contains("Floor", true) -> floor(v)
                    fn.contains("Ceil", true) -> ceil(v)
                    fn.contains("Abs", true) -> abs(v)
                    fn.contains("Root", true) -> if (v >= 0) sqrt(v) else Double.NaN
                    else -> v.roundToLong().toDouble()
                }
                val out = fmt(res)
                vars["[Result]"] = out
                true to "$fn($v) = $out"
            }

            "GST_CALC" -> {
                val amt = num(pill("amt")) ?: return false to "Enter a valid ₹ amount"
                val rate = num(pill("rate")) ?: 18.0
                val remove = pill("mode").contains("Remove", true)
                val finalAmt = if (remove) amt / (1.0 + rate / 100.0) else amt * (1.0 + rate / 100.0)
                val gstPart = abs(finalAmt - amt)
                val out = "₹${fmt(finalAmt)} (GST ${fmt(rate)}%: ₹${fmt(gstPart)})"
                vars["[Result]"] = out
                true to out
            }

            "TIP_SPLIT" -> {
                val total = num(pill("total")) ?: return false to "Enter valid bill total"
                val people = (num(pill("people")) ?: 2.0).coerceAtLeast(1.0)
                val each = total / people
                val out = "₹${fmt(each)} per person (${people.toInt()} people)"
                vars["[Result]"] = out
                true to out
            }

            "PERCENTAGE_CALC" -> {
                val price = num(pill("price")) ?: return false to "Invalid price"
                val disc = num(pill("disc")) ?: 10.0
                val saved = price * disc / 100.0
                val finalPrice = price - saved
                val out = "₹${fmt(finalPrice)} (Saved ₹${fmt(saved)})"
                vars["[Result]"] = out
                true to out
            }

            "EMI_CALC" -> {
                val p = num(pill("p")) ?: return false to "Invalid principal"
                val r = (num(pill("r")) ?: 10.0) / 12.0 / 100.0
                val n = (num(pill("m")) ?: 12.0).coerceAtLeast(1.0)
                val emi = if (r == 0.0) p / n else p * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)
                val out = "₹${fmt(emi)}/month (Total: ₹${fmt(emi * n)})"
                vars["[Result]"] = out
                true to out
            }

            "BMI_CALC" -> {
                val kg = num(pill("kg")) ?: return false to "Invalid weight"
                val cm = num(pill("cm")) ?: return false to "Invalid height"
                val m = cm / 100.0
                val bmi = if (m > 0) kg / (m * m) else 0.0
                val status = when {
                    bmi < 18.5 -> "Underweight"
                    bmi < 25.0 -> "Normal"
                    bmi < 30.0 -> "Overweight"
                    else -> "Obese"
                }
                val out = "BMI ${fmt(bmi)} ($status)"
                vars["[Result]"] = out
                true to out
            }

            "UNIT_LENGTH" -> {
                val v = num(pill("val")) ?: return false to "Invalid number"
                val dir = pill("dir")
                val out = when {
                    dir.startsWith("km") -> "${fmt(v * 0.621371)} miles"
                    dir.startsWith("miles") -> "${fmt(v / 0.621371)} km"
                    dir.startsWith("cm") -> "${fmt(v / 2.54)} inches"
                    dir.startsWith("inches") -> "${fmt(v * 2.54)} cm"
                    dir.startsWith("m ") -> "${fmt(v * 3.28084)} feet"
                    else -> "${fmt(v / 3.28084)} m"
                }
                vars["[Result]"] = out
                true to "$v $dir = $out"
            }

            "UNIT_WEIGHT" -> {
                val v = num(pill("val")) ?: return false to "Invalid number"
                val dir = pill("dir")
                val out = when {
                    dir.startsWith("kg") -> "${fmt(v * 2.20462)} lbs"
                    dir.startsWith("lbs") -> "${fmt(v / 2.20462)} kg"
                    else -> "${fmt(v * 0.035274)} oz"
                }
                vars["[Result]"] = out
                true to "$v $dir = $out"
            }

            "UNIT_TEMP" -> {
                val v = num(pill("val")) ?: return false to "Invalid temp"
                val dir = pill("dir")
                val out = when {
                    dir.startsWith("°C → °F") -> "${fmt(v * 9.0 / 5.0 + 32.0)} °F"
                    dir.startsWith("°F → °C") -> "${fmt((v - 32.0) * 5.0 / 9.0)} °C"
                    else -> "${fmt(v + 273.15)} K"
                }
                vars["[Result]"] = out
                true to "$v $dir = $out"
            }

            "UNIT_DATA" -> {
                val v = num(pill("val")) ?: return false to "Invalid size"
                val dir = pill("dir")
                val out = when {
                    dir.startsWith("MB → GB") -> "${fmt(v / 1024.0)} GB"
                    dir.startsWith("GB → MB") -> "${fmt(v * 1024.0)} MB"
                    else -> "${fmt(v / 1024.0)} MB"
                }
                vars["[Result]"] = out
                true to "$v $dir = $out"
            }

            "NUMBER_FORMAT" -> {
                val v = num(pill("val")) ?: return false to "Invalid number"
                val df = DecimalFormat("##,##,##0.##")
                val out = "₹${df.format(v)}"
                vars["[Result]"] = out
                true to out
            }

            "TEXT_CASE" -> {
                val src = pill("src")
                val mode = pill("mode")
                val out = when {
                    mode.contains("UPPER", true) -> src.uppercase(Locale.getDefault())
                    mode.contains("lower", true) -> src.lowercase(Locale.getDefault())
                    mode.contains("Title", true) -> src.split(" ").joinToString(" ") { w ->
                        w.lowercase().replaceFirstChar { it.uppercase() }
                    }
                    else -> src.lowercase().replaceFirstChar { it.uppercase() }
                }
                vars["[Result]"] = out
                true to out.take(60)
            }

            "TEXT_TRIM_CLEAN" -> {
                val src = pill("src")
                val mode = pill("mode")
                val out = when {
                    mode.contains("Blank", true) -> src.lines().filter { it.isNotBlank() }.joinToString("\n")
                    mode.contains("Digits", true) -> src.replace(Regex("[^0-9]"), "")
                    else -> src.trim().replace(Regex("\\s+"), " ")
                }
                vars["[Result]"] = out
                true to out.take(60)
            }

            "TEXT_REPLACE" -> {
                val out = pill("src").replace(pill("find"), pill("rep"), ignoreCase = true)
                vars["[Result]"] = out
                true to out.take(60)
            }

            "TEXT_SPLIT_GET" -> {
                val sep = when (pill("sep")) {
                    "Comma" -> ","
                    "Newline" -> "\n"
                    else -> " "
                }
                val idx = ((num(pill("idx"))?.toInt() ?: 1) - 1).coerceAtLeast(0)
                val parts = pill("src").split(sep).map { it.trim() }.filter { it.isNotEmpty() }
                val out = parts.getOrNull(idx).orEmpty()
                vars["[Result]"] = out
                true to "Item #${idx + 1}: $out"
            }

            "TEXT_COUNT" -> {
                val src = pill("src")
                val what = pill("what")
                val count = when {
                    what.contains("Char", true) -> src.length
                    what.contains("Line", true) -> if (src.isEmpty()) 0 else src.lines().size
                    else -> src.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                }
                vars["[Result]"] = count.toString()
                true to "$count $what"
            }

            "TEXT_REVERSE" -> {
                val src = pill("src")
                val out = if (pill("mode").contains("Line", true)) src.lines().reversed().joinToString("\n") else src.reversed()
                vars["[Result]"] = out
                true to out.take(60)
            }

            "TEXT_JOIN" -> {
                val out = pill("src").lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(pill("sep"))
                vars["[Result]"] = out
                true to out.take(60)
            }

            "REGEX_EXTRACT" -> {
                val patternType = pill("pattern")
                val src = pill("source")
                val regex = when {
                    patternType.contains("OTP", true) -> Regex("\\b\\d{4,6}\\b")
                    patternType.contains("Amount", true) || patternType.contains("₹") -> Regex("(?:₹|Rs\\.?|INR)\\s?([0-9,]+(?:\\.\\d{1,2})?)")
                    patternType.contains("URL", true) -> Regex("https?://\\S+")
                    patternType.contains("Phone", true) -> Regex("(?:\\+91[\\s-]?)?[6-9]\\d{9}")
                    patternType.contains("Email", true) -> Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
                    patternType.contains("Hash", true) -> Regex("#[A-Za-z0-9_]+")
                    else -> runCatching { Regex(patternType) }.getOrElse { Regex("\\b\\d{4,6}\\b") }
                }
                val match = regex.find(src)?.value
                if (match != null) {
                    vars["[Extracted]"] = match
                    vars["[Result]"] = match
                    true to "Extracted: $match"
                } else {
                    vars["[Extracted]"] = ""
                    true to "No $patternType match found"
                }
            }

            "CLEAN_URL", "TEXT_TRANSFORM" -> {
                val raw = pill("src")
                val cleaned = raw.substringBefore("?").trim()
                vars["[Result]"] = cleaned
                vars["[CleanedUrl]"] = cleaned
                true to "Cleaned: ${cleaned.take(50)}"
            }

            "URL_ENCODE_DECODE" -> {
                val src = pill("src")
                val out = runCatching {
                    if (pill("mode").contains("Decode", true)) URLDecoder.decode(src, "UTF-8")
                    else URLEncoder.encode(src, "UTF-8")
                }.getOrDefault(src)
                vars["[Result]"] = out
                true to out.take(60)
            }

            "BASE64_CODEC" -> {
                val src = pill("src")
                val out = runCatching {
                    if (pill("mode").contains("Decode", true)) String(Base64.decode(src, Base64.DEFAULT))
                    else Base64.encodeToString(src.toByteArray(), Base64.NO_WRAP)
                }.getOrDefault(src)
                vars["[Result]"] = out
                true to out.take(60)
            }

            "HASH_TEXT" -> {
                val algo = pill("algo").ifBlank { "SHA-256" }
                val bytes = MessageDigest.getInstance(algo).digest(pill("src").toByteArray())
                val hex = bytes.joinToString("") { "%02x".format(it) }
                vars["[Result]"] = hex
                true to "$algo: ${hex.take(32)}…"
            }

            "UUID_GENERATE" -> {
                val typeStr = pill("type")
                val out = when {
                    typeStr.contains("UUID", true) -> UUID.randomUUID().toString()
                    typeStr.contains("PIN", true) -> (100000..999999).random().toString()
                    else -> {
                        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#\$%&*!"
                        val rnd = SecureRandom()
                        (1..16).map { chars[rnd.nextInt(chars.length)] }.joinToString("")
                    }
                }
                vars["[Result]"] = out
                true to out
            }

            "MARKDOWN_TO_PLAIN" -> {
                val out = pill("src")
                    .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
                    .replace(Regex("[#*_`~>]"), "")
                    .trim()
                vars["[Result]"] = out
                true to out.take(60)
            }

            "GET_DATETIME" -> {
                val f = pill("fmt")
                val out = if (f.contains("Unix", true)) {
                    (System.currentTimeMillis() / 1000L).toString()
                } else {
                    val pattern = when {
                        f.contains("yyyy-MM-dd") -> "yyyy-MM-dd"
                        f.contains("EEEE") -> "EEEE"
                        f.contains("HH:mm:ss") -> "HH:mm:ss"
                        else -> "dd MMM yyyy, hh:mm a"
                    }
                    SimpleDateFormat(pattern, Locale.getDefault()).format(Date())
                }
                vars["[Result]"] = out
                true to out
            }

            "DATE_MATH" -> {
                val n = num(pill("n"))?.toInt() ?: 7
                val delta = if (pill("op").startsWith("-")) -n else n
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, delta) }
                val out = SimpleDateFormat("dd MMM yyyy (EEEE)", Locale.getDefault()).format(cal.time)
                vars["[Result]"] = out
                true to out
            }

            "DAYS_UNTIL" -> {
                val target = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(pill("date").trim()) }.getOrNull()
                    ?: return false to "Use format YYYY-MM-DD"
                val diffDays = ((target.time - System.currentTimeMillis()) / (1000L * 60 * 60 * 24))
                val out = "$diffDays days remaining"
                vars["[Result]"] = out
                true to out
            }

            "TIMESTAMP_CONVERT" -> {
                val sec = num(pill("ts"))?.toLong() ?: return false to "Invalid Unix timestamp"
                val ms = if (sec > 9999999999L) sec else sec * 1000L
                val out = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(ms))
                vars["[Result]"] = out
                true to out
            }

            "AGE_CALCULATOR" -> {
                val yr = num(pill("year"))?.toInt() ?: return false to "Invalid birth year"
                val nowYr = Calendar.getInstance().get(Calendar.YEAR)
                val out = "${(nowYr - yr).coerceAtLeast(0)} years old"
                vars["[Result]"] = out
                true to out
            }

            else -> null
        }
    }
}
