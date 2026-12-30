package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.computeSportsAgeGroupFromDate
import com.example.data.daysInMonth
import com.example.data.formatBirthDateIso
import com.example.data.parseBirthDateIso
import com.example.localization.AppLanguage
import com.example.ui.theme.LaneTeal
import java.util.Calendar

private val PickerBg = Color(0xFF0F1115)
private val PickerSurface = Color(0xFF181B22)
private val PickerBorder = Color(0xFF262A34)
private val PickerOrange = Color(0xFFFF6B2C)

private fun monthNamesFor(language: AppLanguage): List<String> = when (language) {
    AppLanguage.AR -> listOf(
        "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
        "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
    )
    AppLanguage.FR -> listOf(
        "Jan", "Fév", "Mar", "Avr", "Mai", "Juin",
        "Juil", "Août", "Sep", "Oct", "Nov", "Déc"
    )
    AppLanguage.EN -> listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )
}

/**
 * Full Day / Month / Year birth date selector with automatic day clamping (leap years included)
 * and instant sports age-group calculation (U14 / U16 / U18 / U20 / U23 / Senior).
 */
@Composable
fun BirthDateSelectorRow(
    selectedBirthDateIso: String?,
    fallbackBirthYear: Int? = null,
    language: AppLanguage,
    onBirthDateChanged: (iso: String, year: Int, ageGroup: String?) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String = "birth_date"
) {
    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val years = remember(currentYear) { (currentYear - 5 downTo 1940).toList() }
    val months = remember(language) { monthNamesFor(language) }

    val parsed = remember(selectedBirthDateIso) { parseBirthDateIso(selectedBirthDateIso) }
    val selectedDay = parsed?.third
    val selectedMonth = parsed?.second
    val selectedYear = parsed?.first ?: fallbackBirthYear?.takeIf { it in 1940..(currentYear - 5) }

    val maxDays = remember(selectedYear, selectedMonth) {
        if (selectedYear != null && selectedMonth != null) daysInMonth(selectedYear, selectedMonth) else 31
    }
    val days = remember(maxDays) { (1..maxDays).toList() }

    val sectionLabel = when (language) {
        AppLanguage.AR -> "تاريخ الميلاد (اليوم / الشهر / السنة)"
        AppLanguage.FR -> "Date de naissance (Jour / Mois / Année)"
        AppLanguage.EN -> "Date of birth (Day / Month / Year)"
    }
    val dayPlaceholder = when (language) {
        AppLanguage.AR -> "اليوم"
        AppLanguage.FR -> "Jour"
        AppLanguage.EN -> "Day"
    }
    val monthPlaceholder = when (language) {
        AppLanguage.AR -> "الشهر"
        AppLanguage.FR -> "Mois"
        AppLanguage.EN -> "Month"
    }
    val yearPlaceholder = when (language) {
        AppLanguage.AR -> "السنة"
        AppLanguage.FR -> "Année"
        AppLanguage.EN -> "Year"
    }
    val ageGroupPrefix = when (language) {
        AppLanguage.AR -> "الفئة العمرية: %s"
        AppLanguage.FR -> "Catégorie : %s"
        AppLanguage.EN -> "Category: %s"
    }
    val seniorLabel = when (language) {
        AppLanguage.AR -> "كبار (Senior)"
        AppLanguage.FR -> "Senior"
        AppLanguage.EN -> "Senior"
    }

    val ageGroup = remember(selectedBirthDateIso, selectedYear) {
        computeSportsAgeGroupFromDate(selectedBirthDateIso, selectedYear)
    }

    var dayExpanded by remember { mutableStateOf(false) }
    var monthExpanded by remember { mutableStateOf(false) }
    var yearExpanded by remember { mutableStateOf(false) }

    fun emitSelection(day: Int?, month: Int?, year: Int?) {
        val y = year ?: (currentYear - 18)
        val m = month ?: 1
        val clampedDay = (day ?: 1).coerceIn(1, daysInMonth(y, m))
        val iso = formatBirthDateIso(y, m, clampedDay)
        val group = computeSportsAgeGroupFromDate(iso, y)
        onBirthDateChanged(iso, y, group)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.CalendarMonth,
                contentDescription = sectionLabel,
                tint = PickerOrange,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = sectionLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.88f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Day Selector
            Box(modifier = Modifier.weight(0.85f)) {
                SelectorPill(
                    label = selectedDay?.let { String.format(java.util.Locale.US, "%02d", it) } ?: dayPlaceholder,
                    isSelected = selectedDay != null,
                    onClick = { dayExpanded = true },
                    testTag = "${testTagPrefix}_day_btn"
                )
                DropdownMenu(
                    expanded = dayExpanded,
                    onDismissRequest = { dayExpanded = false },
                    containerColor = PickerSurface,
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    days.forEach { d ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = String.format(java.util.Locale.US, "%02d", d),
                                    color = if (d == selectedDay) PickerOrange else Color.White,
                                    fontWeight = if (d == selectedDay) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                dayExpanded = false
                                emitSelection(day = d, month = selectedMonth, year = selectedYear)
                            }
                        )
                    }
                }
            }

            // Month Selector
            Box(modifier = Modifier.weight(1.2f)) {
                SelectorPill(
                    label = selectedMonth?.let { months.getOrNull(it - 1) } ?: monthPlaceholder,
                    isSelected = selectedMonth != null,
                    onClick = { monthExpanded = true },
                    testTag = "${testTagPrefix}_month_btn"
                )
                DropdownMenu(
                    expanded = monthExpanded,
                    onDismissRequest = { monthExpanded = false },
                    containerColor = PickerSurface,
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    months.forEachIndexed { idx, name ->
                        val m = idx + 1
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = "$m - $name",
                                    color = if (m == selectedMonth) PickerOrange else Color.White,
                                    fontWeight = if (m == selectedMonth) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                monthExpanded = false
                                emitSelection(day = selectedDay, month = m, year = selectedYear)
                            }
                        )
                    }
                }
            }

            // Year Selector
            Box(modifier = Modifier.weight(1.0f)) {
                SelectorPill(
                    label = selectedYear?.toString() ?: yearPlaceholder,
                    isSelected = selectedYear != null,
                    onClick = { yearExpanded = true },
                    testTag = "${testTagPrefix}_year_btn"
                )
                DropdownMenu(
                    expanded = yearExpanded,
                    onDismissRequest = { yearExpanded = false },
                    containerColor = PickerSurface,
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    years.forEach { y ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = y.toString(),
                                    color = if (y == selectedYear) PickerOrange else Color.White,
                                    fontWeight = if (y == selectedYear) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                yearExpanded = false
                                emitSelection(day = selectedDay, month = selectedMonth, year = y)
                            }
                        )
                    }
                }
            }
        }

        if (ageGroup != null) {
            val groupText = if (ageGroup == "SENIOR") seniorLabel else ageGroup
            Text(
                text = String.format(ageGroupPrefix, groupText),
                style = MaterialTheme.typography.labelSmall,
                color = LaneTeal,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.testTag("${testTagPrefix}_age_group_label")
            )
        }
    }
}

@Composable
private fun SelectorPill(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = PickerBg,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) PickerOrange.copy(alpha = 0.85f) else PickerBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (isSelected) Color.White else Color.White.copy(alpha = 0.62f),
                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (isSelected) PickerOrange else Color.White.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
