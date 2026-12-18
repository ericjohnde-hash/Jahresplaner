package de.ericjohnde.jahresplaner.core

import java.time.LocalDate
import java.time.YearMonth

object MojouHtmlParser {
    private val dateMarker = Regex("""openAbsenceWindow\('(\d{8})'\)""")
    private val periodMarker = Regex("""Journal für\s+(\d{1,2})/(\d{4})""")
    private val timeCell = Regex("""iflxMojouTime[^>]*>(.*?)</div>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val rightCell = Regex(
        """iflxMojouTab[12]Right[^>]*>\s*<div[^>]*>(.*?)</div>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
    )
    private val row = Regex("""<tr\b[^>]*>(.*?)</tr>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

    fun isMojou(html: String): Boolean {
        val haystack = html.lowercase()
        return haystack.contains("iflxmojou") &&
            (haystack.contains("fehlgrund") || haystack.contains("tagessaldo") || haystack.contains("tages- saldo"))
    }

    fun parse(html: String): MojouJournal {
        if (!isMojou(html)) {
            error("Kein Interflex-Monatsjournal")
        }
        val period = periodMarker.find(html)?.let { match ->
            YearMonth.of(match.groupValues[2].toInt(), match.groupValues[1].toInt())
        }
        val markers = dateMarker.findAll(html).toList()
        val days = markers.mapIndexed { index, match ->
            val start = match.range.first
            val end = markers.getOrNull(index + 1)?.range?.first ?: html.length
            parseDay(match.groupValues[1], html.substring(start, end))
        }
        return MojouJournal(period, days)
    }

    private fun parseDay(rawDate: String, chunk: String): MojouDay {
        val date = LocalDate.parse(
            "${rawDate.substring(0, 4)}-${rawDate.substring(4, 6)}-${rawDate.substring(6, 8)}",
        )
        val nestedEnd = chunk.indexOf("</table>", ignoreCase = true)
        val summaryEnd = if (nestedEnd >= 0) {
            chunk.indexOf("</tr>", nestedEnd + 8, ignoreCase = true)
        } else {
            -1
        }
        val summary = if (nestedEnd >= 0 && summaryEnd >= 0) {
            chunk.substring(nestedEnd, summaryEnd)
        } else {
            chunk
        }
        val punchHtml = if (summaryEnd >= 0) chunk.substring(summaryEnd) else ""
        val rights = rightCell.findAll(summary).map { HtmlText.strip(it.groupValues[1]) }.toList()
        val times = timeCell.findAll(summary).map { HtmlText.strip(it.groupValues[1]) }.toList()
        val punches = parsePunches(punchHtml, times)
        return MojouDay(
            date = date,
            calendarWeek = HtmlText.strip(tdByWidth(summary, "30")).toIntOrNull(),
            remark = HtmlText.strip(tdByWidth(summary, "160")).ifBlank { null },
            absenceReason = HtmlText.strip(tdByWidth(summary, "125")).ifBlank { null },
            targetMinutes = MojouHours.parse(rights.getOrNull(0)),
            dayBalanceMinutes = MojouHours.parse(rights.getOrNull(1)),
            actualMinutes = MojouHours.parse(rights.getOrNull(2)),
            pauseMinutes = MojouHours.parse(rights.getOrNull(3)),
            balanceMinutes = MojouHours.parse(rights.getOrNull(4)),
            saturdayBonusMinutes = MojouHours.parse(rights.getOrNull(5)),
            holidayBonusMinutes = MojouHours.parse(rights.getOrNull(6)),
            overtimeAvailableMinutes = MojouHours.parse(rights.getOrNull(7)),
            remainingVacationMinutes = MojouHours.parse(rights.getOrNull(8)),
            residualVacationMinutes = MojouHours.parse(rights.getOrNull(9)),
            overtimeUnusedMinutes = MojouHours.parse(rights.getOrNull(17)),
            overtimeUsedMinutes = MojouHours.parse(rights.getOrNull(18)),
            punches = punches,
        )
    }

    private fun parsePunches(html: String, summaryTimes: List<String>): List<MojouPunch> {
        val fromRows = row.findAll(html).mapNotNull { match ->
            val inner = match.groupValues[1]
            if (inner.contains("openAbsenceWindow", ignoreCase = true)) return@mapNotNull null
            val times = timeCell.findAll(inner).map { HtmlText.strip(it.groupValues[1]) }.toList()
            val remark = HtmlText.strip(tdByWidth(inner, "160")).ifBlank { null }
            val reason = HtmlText.strip(tdByWidth(inner, "125")).ifBlank { null }
            val inbound = times.getOrNull(0)?.ifBlank { null }
            val outbound = times.getOrNull(1)?.ifBlank { null }
            if (inbound == null && outbound == null && remark == null && reason == null) {
                null
            } else {
                MojouPunch(inbound, outbound, remark, reason)
            }
        }.toList()
        if (fromRows.isNotEmpty()) {
            val summaryInbound = summaryTimes.getOrNull(0)?.ifBlank { null }
            val summaryOutbound = summaryTimes.getOrNull(1)?.ifBlank { null }
            return if (summaryInbound != null || summaryOutbound != null) {
                listOf(MojouPunch(summaryInbound, summaryOutbound, null, null)) + fromRows
            } else {
                fromRows
            }
        }
        val inbound = summaryTimes.getOrNull(0)?.ifBlank { null }
        val outbound = summaryTimes.getOrNull(1)?.ifBlank { null }
        return if (inbound == null && outbound == null) {
            emptyList()
        } else {
            listOf(MojouPunch(inbound, outbound, null, null))
        }
    }

    private fun tdByWidth(html: String, width: String): String {
        val match = Regex(
            """<td\b[^>]*width="$width"[^>]*>([\s\S]*?)</td>""",
            RegexOption.IGNORE_CASE,
        ).find(html)
        return match?.groupValues?.get(1).orEmpty()
    }
}

internal object HtmlText {
    private val tags = Regex("<[^>]+>")
    private val scripts = Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE)
    private val whitespace = Regex("\\s+")
    private val numericEntity = Regex("&#(\\d+);")
    private val hexEntity = Regex("&#x([0-9a-fA-F]+);")

    fun strip(html: String): String {
        var text = scripts.replace(html, " ")
        text = tags.replace(text, " ")
        text = unescape(text)
        return whitespace.replace(text, " ").trim()
    }

    fun unescape(value: String): String {
        var text = value
            .replace("&nbsp;", " ")
            .replace("&#160;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
        text = numericEntity.replace(text) { match ->
            match.groupValues[1].toInt().toChar().toString()
        }
        text = hexEntity.replace(text) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
        return text.replace('\u00a0', ' ')
    }
}
