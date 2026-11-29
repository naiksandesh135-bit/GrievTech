package com.grievtech.app.util

import java.util.regex.Pattern

enum class ChatIntent {
    GREETING,
    SUBMIT_HELP,
    TRACK_HELP,
    STATUS_HELP,
    PHOTO_LOCATION_HELP,
    EMERGENCY_HELP,
    DUPLICATE_HELP,
    LANGUAGE_HELP,
    FEEDBACK_HELP,
    THANKS,
    EMERGENCY_DANGER,
    TRACKING_LOOKUP,
    UNKNOWN
}

data class QuickReply(
    val label: String,
    val textToSend: String,
    val navigateTrackingId: String? = null
)

object ChatEngine {

    private val trackingIdPattern: Pattern = Pattern.compile("(?i)GT-?\\d{6}")

    fun extractTrackingId(text: String): String? {
        val matcher = trackingIdPattern.matcher(text)
        if (matcher.find()) {
            val raw = matcher.group().uppercase()
            return if (!raw.contains("-")) {
                "GT-" + raw.substring(2)
            } else {
                raw
            }
        }
        return null
    }

    fun normalizeText(input: String): String {
        return input.trim().lowercase().replace(Regex("[^a-z0-9\\s]"), "")
    }

    fun detectIntent(input: String): ChatIntent {
        val trackingId = extractTrackingId(input)
        if (trackingId != null) return ChatIntent.TRACKING_LOOKUP

        val norm = normalizeText(input)

        return when {
            norm.contains("hi") || norm.contains("hello") || norm.contains("namaste") || norm.contains("namaskara") || norm.contains("vanakkam") -> ChatIntent.GREETING
            norm.contains("submit") || norm.contains("file") || norm.contains("lodge") || norm.contains("create") -> ChatIntent.SUBMIT_HELP
            norm.contains("track") || norm.contains("status of") || norm.contains("where is my") -> ChatIntent.TRACK_HELP
            norm.contains("status") || norm.contains("meaning") || norm.contains("assigned") || norm.contains("in progress") || norm.contains("resolved") || norm.contains("closed") -> ChatIntent.STATUS_HELP
            norm.contains("photo") || norm.contains("image") || norm.contains("location") || norm.contains("gps") || norm.contains("exif") || norm.contains("geotag") -> ChatIntent.PHOTO_LOCATION_HELP
            norm.contains("emergency") || norm.contains("urgent") || norm.contains("danger") || norm.contains("wire") || norm.contains("manhole") -> ChatIntent.EMERGENCY_HELP
            norm.contains("duplicate") || norm.contains("group") || norm.contains("similar") || norm.contains("same issue") -> ChatIntent.DUPLICATE_HELP
            norm.contains("language") || norm.contains("kannada") || norm.contains("hindi") || norm.contains("tamil") || norm.contains("telugu") -> ChatIntent.LANGUAGE_HELP
            norm.contains("feedback") || norm.contains("rate") || norm.contains("rating") || norm.contains("review") -> ChatIntent.FEEDBACK_HELP
            norm.contains("thank") || norm.contains("thanks") || norm.contains("dhanyavada") || norm.contains("shukriya") -> ChatIntent.THANKS
            else -> ChatIntent.UNKNOWN
        }
    }

    fun getInitialQuickReplies(): List<QuickReply> {
        return listOf(
            QuickReply("How to submit?", "How do I submit a complaint?"),
            QuickReply("Track complaint", "How can I track my complaint?"),
            QuickReply("Status meanings", "What do the complaint statuses mean?"),
            QuickReply("Photo & Location rules", "What are the rules for photos and location?"),
            QuickReply("Emergency issues", "What counts as an emergency?")
        )
    }

    fun getResponseForIntent(intent: ChatIntent): Pair<String, List<QuickReply>> {
        return when (intent) {
            ChatIntent.GREETING -> Pair(
                "Hello! Welcome to GrievTech Assistant. How can I help you today?",
                getInitialQuickReplies()
            )
            ChatIntent.SUBMIT_HELP -> Pair(
                "To submit a grievance:\n1. Tap 'Submit Complaint' on your dashboard.\n2. Choose a category and enter a title and description.\n3. Add a photo or location. Ensure GPS is ON or attach a geotagged photo.\n4. Tap Submit to get your tracking ID!",
                listOf(
                    QuickReply("Photo & Location rules", "What are the rules for photos and location?"),
                    QuickReply("Track complaint", "How can I track my complaint?")
                )
            )
            ChatIntent.TRACK_HELP -> Pair(
                "You can track your complaint in two ways:\n1. Enter your tracking ID (e.g. GT-123456) right here in this chat to get instant status!\n2. Tap 'Track Complaint' on the home dashboard.",
                listOf(
                    QuickReply("Status meanings", "What do the complaint statuses mean?")
                )
            )
            ChatIntent.STATUS_HELP -> Pair(
                "Status Meanings:\n• Submitted: Received by the portal.\n• Assigned: Routed to the municipal department.\n• In Progress: Field team is addressing the issue.\n• Resolved: Problem fixed by municipal staff.\n• Closed: Verified and closed.",
                listOf(
                    QuickReply("How to track?", "How can I track my complaint?")
                )
            )
            ChatIntent.PHOTO_LOCATION_HELP -> Pair(
                "Photo & Location Rules:\n• If GPS is enabled: Any camera photo or image works.\n• If GPS is disabled: Photo MUST contain EXIF geotag coordinates (latitude & longitude) to verify location.",
                listOf(
                    QuickReply("How to submit?", "How do I submit a complaint?")
                )
            )
            ChatIntent.EMERGENCY_HELP -> Pair(
                "Emergency Priority:\nSelect 'Emergency' ONLY for severe, immediate public hazards like open electrical wires, major water pipe bursts, or uncovered deep manholes. For police or ambulance emergencies, call 112 directly.",
                listOf(
                    QuickReply("How to submit?", "How do I submit a complaint?")
                )
            )
            ChatIntent.DUPLICATE_HELP -> Pair(
                "GrievTech automatically detects similar grievances nearby in the same category. Duplicate reports are grouped into a single master ticket to speed up municipal response!",
                getInitialQuickReplies()
            )
            ChatIntent.LANGUAGE_HELP -> Pair(
                "You can change the app language anytime! Tap the Globe icon in the top right bar and select English, Kannada, Hindi, Tamil, or Telugu.",
                getInitialQuickReplies()
            )
            ChatIntent.FEEDBACK_HELP -> Pair(
                "We value your feedback! Tap 'Rate Our System' on the home screen to give us a star rating and suggestions.",
                getInitialQuickReplies()
            )
            ChatIntent.THANKS -> Pair(
                "You're very welcome! Let me know if you need help with anything else.",
                getInitialQuickReplies()
            )
            ChatIntent.EMERGENCY_DANGER -> Pair(
                "For immediate life-threatening emergencies, please call local emergency services at 112 or 100 directly.",
                getInitialQuickReplies()
            )
            else -> Pair(
                "I didn't quite understand that. Try asking about how to submit, status meanings, or enter a tracking ID like GT-100001.",
                getInitialQuickReplies()
            )
        }
    }
}
