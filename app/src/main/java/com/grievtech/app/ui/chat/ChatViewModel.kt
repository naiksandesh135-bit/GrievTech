package com.grievtech.app.ui.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grievtech.app.data.repository.ComplaintRepository
import com.grievtech.app.util.ChatEngine
import com.grievtech.app.util.QuickReply
import com.grievtech.app.util.Resource
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class ChatSender {
    USER, BOT
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val sender: ChatSender,
    val text: String,
    val timestamp: String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()),
    val quickReplies: List<QuickReply> = emptyList(),
    val trackingId: String? = null
)

@HiltViewModel
class ChatViewModel @Inject constructor(
    private val complaintRepository: ComplaintRepository
) : ViewModel() {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isTyping = MutableStateFlow(false)
    val isTyping: StateFlow<Boolean> = _isTyping.asStateFlow()

    init {
        resetChat()
    }

    fun resetChat() {
        val welcomeMsg = ChatMessage(
            sender = ChatSender.BOT,
            text = "Hello! I am GrievTech Automated Assistant. How can I help you today?",
            quickReplies = ChatEngine.getInitialQuickReplies()
        )
        _messages.value = listOf(welcomeMsg)
    }

    fun sendMessage(userText: String) {
        if (userText.isBlank() || _isTyping.value) return

        val trimmed = userText.trim()
        val userMsg = ChatMessage(
            sender = ChatSender.USER,
            text = trimmed
        )
        _messages.value = _messages.value + userMsg

        viewModelScope.launch {
            _isTyping.value = true
            delay(400)

            val trackingId = ChatEngine.extractTrackingId(trimmed)
            if (trackingId != null) {
                val result = complaintRepository.trackByTrackingId(trackingId)
                _isTyping.value = false
                when (result) {
                    is Resource.Success -> {
                        val c = result.data
                        val replyText = "Found Grievance $trackingId:\n" +
                                "• Title: ${c.title}\n" +
                                "• Category: ${c.category.dbValue}\n" +
                                "• Status: ${c.status.dbValue}\n" +
                                "• Priority: ${c.priority.name}"

                        val botMsg = ChatMessage(
                            sender = ChatSender.BOT,
                            text = replyText,
                            quickReplies = listOf(
                                QuickReply(
                                    label = "Open details",
                                    textToSend = "Open details for $trackingId",
                                    navigateTrackingId = trackingId
                                )
                            )
                        )
                        _messages.value = _messages.value + botMsg
                    }
                    is Resource.Error -> {
                        val botMsg = ChatMessage(
                            sender = ChatSender.BOT,
                            text = "Could not find grievance with ID $trackingId. Please check the tracking ID and try again.",
                            quickReplies = ChatEngine.getInitialQuickReplies()
                        )
                        _messages.value = _messages.value + botMsg
                    }
                    is Resource.Loading -> {}
                }
            } else {
                val intent = ChatEngine.detectIntent(trimmed)
                val (botText, replies) = ChatEngine.getResponseForIntent(intent)
                _isTyping.value = false

                val botMsg = ChatMessage(
                    sender = ChatSender.BOT,
                    text = botText,
                    quickReplies = replies
                )
                _messages.value = _messages.value + botMsg
            }
        }
    }
}
