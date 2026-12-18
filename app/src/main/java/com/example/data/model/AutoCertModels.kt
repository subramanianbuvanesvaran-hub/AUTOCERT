package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class AutomationStatus {
    DRAFT, PROCESSING, PAUSED, COMPLETED, CANCELLED, ARCHIVED;
    companion object {
        fun safeParse(raw: String?): AutomationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DRAFT
    }
}

enum class ValidationStatus {
    VALID, MISSING_NAME, INVALID_EMAIL, DUPLICATE;
    companion object {
        fun safeParse(raw: String?): ValidationStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: VALID
    }
}

enum class CertGenStatus {
    PENDING, GENERATED, FAILED;
    companion object {
        fun safeParse(raw: String?): CertGenStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class EmailDeliveryStatus {
    PENDING, QUEUED, SENT, FAILED;
    companion object {
        fun safeParse(raw: String?): EmailDeliveryStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: PENDING
    }
}

enum class TemplateSourceType {
    BUILTIN, CUSTOM_IMAGE, CUSTOM_PDF, CUSTOM_TEXT;
    companion object {
        fun safeParse(raw: String?): TemplateSourceType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: BUILTIN
    }
}

@Keep
@IgnoreExtraProperties
data class TextMappingField(
    val id: String = "",
    val label: String = "",
    val placeholder: String = "{{PARTICIPANT_NAME}}",
    val excelColumn: String = "Participant Name",
    val xPercent: Double = 0.5,
    val yPercent: Double = 0.48,
    val fontFamily: String = "Poppins",
    val fontSizeSp: Int = 28,
    val colorHex: String = "#111315",
    val alignment: String = "CENTER",
    val bold: Boolean = true,
    val italic: Boolean = false,
    val letterSpacing: Double = 0.0
) {
    fun toMap(): Map<String, Any> = mapOf(
        "id" to id,
        "label" to label,
        "placeholder" to placeholder,
        "excelColumn" to excelColumn,
        "xPercent" to xPercent,
        "yPercent" to yPercent,
        "fontFamily" to fontFamily,
        "fontSizeSp" to fontSizeSp,
        "colorHex" to colorHex,
        "alignment" to alignment,
        "bold" to bold,
        "italic" to italic,
        "letterSpacing" to letterSpacing
    )

    companion object {
        fun fromMap(map: Map<*, *>): TextMappingField = TextMappingField(
            id = map["id"] as? String ?: "",
            label = map["label"] as? String ?: "",
            placeholder = map["placeholder"] as? String ?: "{{PARTICIPANT_NAME}}",
            excelColumn = map["excelColumn"] as? String ?: "Participant Name",
            xPercent = (map["xPercent"] as? Number)?.toDouble() ?: 0.5,
            yPercent = (map["yPercent"] as? Number)?.toDouble() ?: 0.48,
            fontFamily = map["fontFamily"] as? String ?: "Poppins",
            fontSizeSp = (map["fontSizeSp"] as? Number)?.toInt() ?: 24,
            colorHex = map["colorHex"] as? String ?: "#111315",
            alignment = map["alignment"] as? String ?: "CENTER",
            bold = map["bold"] as? Boolean ?: false,
            italic = map["italic"] as? Boolean ?: false,
            letterSpacing = (map["letterSpacing"] as? Number)?.toDouble() ?: 0.0
        )

        fun defaultMappings(): List<TextMappingField> = listOf(
            TextMappingField(
                id = "m_title",
                label = "Certificate Heading",
                placeholder = "CERTIFICATE OF {{CERTIFICATE_TYPE}}",
                excelColumn = "Certificate Type",
                xPercent = 0.5,
                yPercent = 0.25,
                fontFamily = "Poppins",
                fontSizeSp = 22,
                colorHex = "#00A36C",
                alignment = "CENTER",
                bold = true,
                italic = false,
                letterSpacing = 1.5
            ),
            TextMappingField(
                id = "m_name",
                label = "Participant Name",
                placeholder = "{{PARTICIPANT_NAME}}",
                excelColumn = "Participant Name",
                xPercent = 0.5,
                yPercent = 0.47,
                fontFamily = "Poppins",
                fontSizeSp = 36,
                colorHex = "#111315",
                alignment = "CENTER",
                bold = true,
                italic = false,
                letterSpacing = 0.5
            ),
            TextMappingField(
                id = "m_event",
                label = "Event & Citation",
                placeholder = "For outstanding participation in {{EVENT_NAME}}",
                excelColumn = "Event Name",
                xPercent = 0.5,
                yPercent = 0.62,
                fontFamily = "Inter",
                fontSizeSp = 15,
                colorHex = "#374151",
                alignment = "CENTER",
                bold = false,
                italic = false,
                letterSpacing = 0.0
            ),
            TextMappingField(
                id = "m_org_date",
                label = "Organization & Date",
                placeholder = "{{ORGANIZATION_NAME}}  •  {{EVENT_DATE}}",
                excelColumn = "Organization",
                xPercent = 0.5,
                yPercent = 0.74,
                fontFamily = "Inter",
                fontSizeSp = 13,
                colorHex = "#4B5563",
                alignment = "CENTER",
                bold = true,
                italic = false,
                letterSpacing = 0.5
            )
        )
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val senderName: String = "",
    val senderEmail: String = "",
    val emailProvider: String = "GMAIL_API",
    val emailConnected: Boolean = false,
    val defaultCertFormat: String = "PDF",
    val defaultEmailTemplate: String = DEFAULT_EMAIL_BODY,
    val dateFormat: String = "MMM dd, yyyy",
    val timeZone: String = "UTC",
    val notifyCompletion: Boolean = true,
    val notifyFailures: Boolean = true,
    val notifySecurity: Boolean = true,
    val demoModeEnabled: Boolean = false,
    @ServerTimestamp val lastConnectedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectName: String = "",
    val eventName: String = "",
    val organizationName: String = "",
    val eventDate: String = "",
    val status: String = AutomationStatus.DRAFT.name,
    val currentStep: Long = 1L,
    val senderName: String = "",
    val senderEmail: String = "",
    val excelFileName: String = "",
    val excelFileSizeBytes: Long = 0L,
    val templateId: String = "builtin_participation",
    val templateName: String = "Participation Certificate",
    val templateSourceType: String = TemplateSourceType.BUILTIN.name,
    val templateUriOrKey: String = "participation",
    val emailSubject: String = DEFAULT_EMAIL_SUBJECT,
    val emailBody: String = DEFAULT_EMAIL_BODY,
    val attachmentPattern: String = "{{PARTICIPANT_NAME}}_Certificate.pdf",
    val testEmailVerified: Boolean = false,
    val totalParticipants: Long = 0L,
    val validParticipants: Long = 0L,
    val certsGenerated: Long = 0L,
    val emailsSent: Long = 0L,
    val emailsFailed: Long = 0L,
    val emailsPending: Long = 0L,
    val mappings: List<Map<String, Any>> = TextMappingField.defaultMappings().map { it.toMap() },
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedMappings(): List<TextMappingField> =
        if (mappings.isEmpty()) TextMappingField.defaultMappings()
        else mappings.map { TextMappingField.fromMap(it) }

    fun statusEnum(): AutomationStatus = AutomationStatus.safeParse(status)
    fun templateSourceEnum(): TemplateSourceType = TemplateSourceType.safeParse(templateSourceType)
}

@Keep
@IgnoreExtraProperties
data class ParticipantRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val automationId: String = "",
    val name: String = "",
    val email: String = "",
    val certificateType: String = "Participation",
    val customFields: Map<String, String> = emptyMap(),
    val validationStatus: String = ValidationStatus.VALID.name,
    val excluded: Boolean = false,
    val certStatus: String = CertGenStatus.PENDING.name,
    val emailStatus: String = EmailDeliveryStatus.PENDING.name,
    val certFileName: String = "",
    val certLocalPath: String = "",
    val errorDetails: String = "",
    val idempotencyKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun validationEnum(): ValidationStatus = ValidationStatus.safeParse(validationStatus)
    fun certStatusEnum(): CertGenStatus = CertGenStatus.safeParse(certStatus)
    fun emailStatusEnum(): EmailDeliveryStatus = EmailDeliveryStatus.safeParse(emailStatus)
}

@Keep
@IgnoreExtraProperties
data class CertificateTemplate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Participation",
    val sourceType: String = TemplateSourceType.BUILTIN.name,
    val builtInKey: String = "participation",
    val localUri: String = "",
    val orientation: String = "LANDSCAPE",
    val widthPx: Long = 1684L,
    val heightPx: Long = 1190L,
    val defaultMappings: List<Map<String, Any>> = TextMappingField.defaultMappings().map { it.toMap() },
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun sourceEnum(): TemplateSourceType = TemplateSourceType.safeParse(sourceType)
    fun parsedMappings(): List<TextMappingField> =
        if (defaultMappings.isEmpty()) TextMappingField.defaultMappings()
        else defaultMappings.map { TextMappingField.fromMap(it) }
}

@Keep
@IgnoreExtraProperties
data class GeneratedCertificate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val automationId: String = "",
    val projectName: String = "",
    val eventName: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val participantEmail: String = "",
    val certificateType: String = "Participation",
    val fileName: String = "",
    val localPdfPath: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmailLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val automationId: String = "",
    val certificateId: String = "",
    val participantId: String = "",
    val participantName: String = "",
    val recipientEmail: String = "",
    val subject: String = "",
    val attachmentName: String = "",
    val status: String = EmailDeliveryStatus.PENDING.name,
    val provider: String = "GMAIL_API",
    val errorDetails: String = "",
    val idempotencyKey: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun statusEnum(): EmailDeliveryStatus = EmailDeliveryStatus.safeParse(status)
}

const val DEFAULT_EMAIL_SUBJECT = "Your {{CERTIFICATE_TYPE}} Certificate – {{EVENT_NAME}}"

const val DEFAULT_EMAIL_BODY = """Dear {{PARTICIPANT_NAME}},

Greetings from {{ORGANIZATION_NAME}}!

We are delighted to inform you that you have successfully participated in {{EVENT_NAME}}.

As a token of appreciation, we are pleased to share your personalized e-certificate attached to this email.

Thank you for your participation and contribution. We look forward to your continued involvement in our future events.

Best Regards,

Event Organising Team
{{ORGANIZATION_NAME}}"""

fun createAutomationPayload(
    userId: String,
    projectName: String,
    eventName: String,
    organizationName: String,
    eventDate: String,
    senderName: String,
    senderEmail: String
): Map<String, Any> = mapOf(
    "userId" to userId,
    "projectName" to projectName.take(150),
    "eventName" to eventName.take(150),
    "organizationName" to organizationName.take(150),
    "eventDate" to eventDate.take(60),
    "status" to AutomationStatus.DRAFT.name,
    "currentStep" to 1,
    "senderName" to senderName.take(120),
    "senderEmail" to senderEmail.take(200),
    "excelFileName" to "",
    "excelFileSizeBytes" to 0,
    "templateId" to "builtin_participation",
    "templateName" to "Participation Certificate",
    "templateSourceType" to TemplateSourceType.BUILTIN.name,
    "templateUriOrKey" to "participation",
    "emailSubject" to DEFAULT_EMAIL_SUBJECT,
    "emailBody" to DEFAULT_EMAIL_BODY,
    "attachmentPattern" to "{{PARTICIPANT_NAME}}_Certificate.pdf",
    "testEmailVerified" to false,
    "totalParticipants" to 0,
    "validParticipants" to 0,
    "certsGenerated" to 0,
    "emailsSent" to 0,
    "emailsFailed" to 0,
    "emailsPending" to 0,
    "mappings" to TextMappingField.defaultMappings().map { it.toMap() },
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)
