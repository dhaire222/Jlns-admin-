package com.example.localization

import androidx.compose.runtime.Immutable
import com.example.data.AttendanceStatus
import com.example.data.EmergencyCategory
import com.example.data.EquipmentStatus

@Immutable
data class TeamOpsStrings(
    val sectionTitle: String,
    val chipEquipment: String,
    val chipSchedule: String,
    val chipAttendance: String,
    val chipNotes: String,
    val chipEmergency: String,
    // Equipment
    val addEquipment: String,
    val editEquipment: String,
    val equipmentNameLabel: String,
    val equipmentQtyLabel: String,
    val equipmentNotesLabel: String,
    val statusReady: String,
    val statusMaintenance: String,
    val statusLow: String,
    val noEquipment: String,
    val equipmentSaved: String,
    // Schedule & Transport
    val addSchedule: String,
    val scheduleTitleLabel: String,
    val scheduleDateLabel: String,
    val scheduleTimeLabel: String,
    val scheduleLocationLabel: String,
    val scheduleMeetingLabel: String,
    val scheduleTransportLabel: String,
    val meetingPointPrefix: String,
    val allDaysChip: String,
    val noSchedules: String,
    val scheduleAdded: String,
    // Attendance
    val attendanceCoachOnlyHint: String,
    val attendancePresent: String,
    val attendanceAbsent: String,
    val attendanceLate: String,
    val attendanceUpdated: String,
    val attendanceUnmarked: String,
    val todayLabel: String,
    // Quick Notes
    val addNotePlaceholder: String,
    val addNoteBtn: String,
    val noNotes: String,
    val noteAdded: String,
    // Emergency Directory
    val addContact: String,
    val contactNameLabel: String,
    val contactRoleLabel: String,
    val contactPhoneLabel: String,
    val catMedical: String,
    val catCoach: String,
    val catStadium: String,
    val catTransport: String,
    val callNow: String,
    val copyNumber: String,
    val numberCopied: String,
    val noContacts: String,
    val contactAdded: String
) {
    fun equipmentStatusLabel(status: EquipmentStatus): String = when (status) {
        EquipmentStatus.READY -> statusReady
        EquipmentStatus.MAINTENANCE -> statusMaintenance
        EquipmentStatus.LOW -> statusLow
    }

    fun attendanceLabel(status: AttendanceStatus): String = when (status) {
        AttendanceStatus.PRESENT -> attendancePresent
        AttendanceStatus.ABSENT -> attendanceAbsent
        AttendanceStatus.LATE -> attendanceLate
    }

    fun categoryLabel(category: EmergencyCategory): String = when (category) {
        EmergencyCategory.MEDICAL -> catMedical
        EmergencyCategory.COACH -> catCoach
        EmergencyCategory.STADIUM -> catStadium
        EmergencyCategory.TRANSPORT -> catTransport
    }
}

fun teamOpsStringsFor(language: AppLanguage): TeamOpsStrings = when (language) {
    AppLanguage.AR -> TeamOpsStrings(
        sectionTitle = "العمليات اليومية للفريق",
        chipEquipment = "المعدات",
        chipSchedule = "المواعيد",
        chipAttendance = "الحضور",
        chipNotes = "المفكرة",
        chipEmergency = "الطوارئ",
        addEquipment = "إضافة معدة",
        editEquipment = "تعديل المعدة",
        equipmentNameLabel = "اسم المعدة أو المستلزم",
        equipmentQtyLabel = "الكمية",
        equipmentNotesLabel = "ملاحظة (اختياري)",
        statusReady = "جاهز",
        statusMaintenance = "يحتاج صيانة",
        statusLow = "ناقص",
        noEquipment = "لا توجد معدات مسجّلة بعد.",
        equipmentSaved = "تم حفظ المعدة بنجاح",
        addSchedule = "إضافة موعد",
        scheduleTitleLabel = "عنوان الجلسة أو التنقل",
        scheduleDateLabel = "التاريخ (YYYY-MM-DD)",
        scheduleTimeLabel = "الوقت (مثل 07:30)",
        scheduleLocationLabel = "المكان / الملعب",
        scheduleMeetingLabel = "نقطة التجمع",
        scheduleTransportLabel = "ملاحظة التنقل (اختياري)",
        meetingPointPrefix = "التجمع:",
        allDaysChip = "الكل",
        noSchedules = "لا توجد مواعيد أو تنقلات مجدولة حالياً.",
        scheduleAdded = "تمت إضافة الموعد بنجاح",
        attendanceCoachOnlyHint = "قائمة الحضور اليومية للعرض فقط — يمكن تعديلها من طرف المدرب فقط.",
        attendancePresent = "حاضر",
        attendanceAbsent = "غائب",
        attendanceLate = "متأخر",
        attendanceUpdated = "تم تحديث الحضور",
        attendanceUnmarked = "غير مسجّل",
        todayLabel = "اليوم",
        addNotePlaceholder = "أضف مهمة سريعة أو تذكير للفريق...",
        addNoteBtn = "إضافة",
        noNotes = "المفكرة فارغة حالياً.",
        noteAdded = "تمت إضافة الملاحظة",
        addContact = "إضافة جهة اتصال",
        contactNameLabel = "الاسم أو الجهة",
        contactRoleLabel = "الصفة / الخدمة",
        contactPhoneLabel = "رقم الهاتف",
        catMedical = "إسعاف وطب",
        catCoach = "تدريب",
        catStadium = "ملعب",
        catTransport = "نقل",
        callNow = "اتصال",
        copyNumber = "نسخ",
        numberCopied = "تم نسخ الرقم",
        noContacts = "لم تُضف جهات اتصال طوارئ بعد.",
        contactAdded = "تمت إضافة جهة الاتصال"
    )

    AppLanguage.FR -> TeamOpsStrings(
        sectionTitle = "Opérations de l'équipe",
        chipEquipment = "Matériel",
        chipSchedule = "Horaires",
        chipAttendance = "Présence",
        chipNotes = "Notes",
        chipEmergency = "Urgences",
        addEquipment = "Ajouter matériel",
        editEquipment = "Modifier",
        equipmentNameLabel = "Nom de l'équipement",
        equipmentQtyLabel = "Quantité",
        equipmentNotesLabel = "Note (optionnel)",
        statusReady = "Prêt",
        statusMaintenance = "Maintenance",
        statusLow = "Manquant",
        noEquipment = "Aucun équipement enregistré.",
        equipmentSaved = "Équipement enregistré",
        addSchedule = "Ajouter créneau",
        scheduleTitleLabel = "Titre de la séance / trajet",
        scheduleDateLabel = "Date (YYYY-MM-DD)",
        scheduleTimeLabel = "Heure (ex. 07:30)",
        scheduleLocationLabel = "Lieu / Stade",
        scheduleMeetingLabel = "Point de rassemblement",
        scheduleTransportLabel = "Note transport (optionnel)",
        meetingPointPrefix = "RDV :",
        allDaysChip = "Tous",
        noSchedules = "Aucun horaire ou trajet planifié.",
        scheduleAdded = "Créneau ajouté",
        attendanceCoachOnlyHint = "Lecture seule — seul le coach vérifié peut modifier la présence.",
        attendancePresent = "Présent",
        attendanceAbsent = "Absent",
        attendanceLate = "Retard",
        attendanceUpdated = "Présence mise à jour",
        attendanceUnmarked = "Non marqué",
        todayLabel = "Aujourd'hui",
        addNotePlaceholder = "Ajouter une tâche ou un rappel rapide...",
        addNoteBtn = "Ajouter",
        noNotes = "Aucune note pour l'instant.",
        noteAdded = "Note ajoutée",
        addContact = "Ajouter contact",
        contactNameLabel = "Nom / Service",
        contactRoleLabel = "Rôle",
        contactPhoneLabel = "Téléphone",
        catMedical = "Médical",
        catCoach = "Coach",
        catStadium = "Stade",
        catTransport = "Transport",
        callNow = "Appeler",
        copyNumber = "Copier",
        numberCopied = "Numéro copié",
        noContacts = "Aucun contact d'urgence ajouté.",
        contactAdded = "Contact ajouté"
    )

    AppLanguage.EN -> TeamOpsStrings(
        sectionTitle = "Team Operations",
        chipEquipment = "Gear",
        chipSchedule = "Schedule",
        chipAttendance = "Attendance",
        chipNotes = "Notes",
        chipEmergency = "Emergency",
        addEquipment = "Add Gear",
        editEquipment = "Edit Gear",
        equipmentNameLabel = "Equipment / supply name",
        equipmentQtyLabel = "Quantity",
        equipmentNotesLabel = "Notes (optional)",
        statusReady = "Ready",
        statusMaintenance = "Needs Repair",
        statusLow = "Low",
        noEquipment = "No equipment tracked yet.",
        equipmentSaved = "Equipment saved",
        addSchedule = "Add Slot",
        scheduleTitleLabel = "Session or transport title",
        scheduleDateLabel = "Date (YYYY-MM-DD)",
        scheduleTimeLabel = "Time (e.g. 07:30)",
        scheduleLocationLabel = "Location / Track",
        scheduleMeetingLabel = "Meeting point",
        scheduleTransportLabel = "Transport note (optional)",
        meetingPointPrefix = "Meet:",
        allDaysChip = "All",
        noSchedules = "No scheduled sessions or pickups yet.",
        scheduleAdded = "Schedule added",
        attendanceCoachOnlyHint = "View only — daily attendance can only be edited by the coach.",
        attendancePresent = "Present",
        attendanceAbsent = "Absent",
        attendanceLate = "Late",
        attendanceUpdated = "Attendance updated",
        attendanceUnmarked = "Unmarked",
        todayLabel = "Today",
        addNotePlaceholder = "Add a quick team task or reminder...",
        addNoteBtn = "Add",
        noNotes = "No shared notes yet.",
        noteAdded = "Note added",
        addContact = "Add Contact",
        contactNameLabel = "Name or service",
        contactRoleLabel = "Role",
        contactPhoneLabel = "Phone number",
        catMedical = "Medical",
        catCoach = "Coach",
        catStadium = "Stadium",
        catTransport = "Transport",
        callNow = "Call",
        copyNumber = "Copy",
        numberCopied = "Number copied",
        noContacts = "No emergency contacts added yet.",
        contactAdded = "Contact added"
    )
}
