package com.duodiet.app.ui.screens.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.duodiet.app.data.model.AiChatRequest
import com.duodiet.app.data.remote.ApiClient
import com.duodiet.app.ui.theme.*
import kotlinx.coroutines.launch

data class ChatMessage(
    val sender: String, // "user" or "ai"
    val text: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeminiChatSheet(
    initialPrompt: String = "",
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val messages = remember {
        mutableStateListOf(
            ChatMessage("ai", "Cześć! Jestem Twoim inteligentnym asystentem kulinarno-dietetycznym DuoDiet. W czym mogę Ci dzisiaj pomóc? (Dopasowanie garnka, zamienniki składników, optymalizacja makro)")
        )
    }

    LaunchedEffect(initialPrompt) {
        if (initialPrompt.isNotBlank()) {
            // Automatycznie wyślij initial prompt jeśli podany
            messages.add(ChatMessage("user", initialPrompt))
            isLoading = true
            coroutineScope.launch {
                try {
                    val res = ApiClient.service.chatWithAi(
                        AiChatRequest(message = initialPrompt)
                    )
                    messages.add(ChatMessage("ai", res.reply))
                } catch (e: Exception) {
                    messages.add(ChatMessage("ai", "Błąd połączenia z serwerem AI: ${e.localizedMessage ?: "Spróbuj ponownie później."}"))
                } finally {
                    isLoading = false
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            // Nagłówek
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Emerald50),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = Emerald600,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "DuoDiet AI Asystent",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Slate900
                        )
                        Text(
                            text = "Napędzany przez Google Gemini",
                            fontSize = 12.sp,
                            color = Slate500
                        )
                    }
                }

                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Zamknij")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Divider(color = Slate200)

            // Wiadomości
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages) { msg ->
                    val isAi = msg.sender == "ai"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isAi) Arrangement.Start else Arrangement.End
                    ) {
                        Surface(
                            color = if (isAi) Slate100 else Emerald600,
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isAi) 4.dp else 16.dp,
                                bottomEnd = if (isAi) 16.dp else 4.dp
                            ),
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Text(
                                text = msg.text,
                                color = if (isAi) Slate800 else Color.White,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                }

                if (isLoading) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = Emerald600
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DuoDiet myśli...",
                                fontSize = 13.sp,
                                color = Slate500
                            )
                        }
                    }
                }
            }

            // Pole wprowadzania
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Zadaj pytanie asystentowi...", fontSize = 14.sp) },
                    singleLine = false,
                    maxLines = 3,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Emerald600,
                        unfocusedBorderColor = Slate200
                    ),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                IconButton(
                    onClick = {
                        val prompt = inputText.trim()
                        if (prompt.isNotBlank() && !isLoading) {
                            messages.add(ChatMessage("user", prompt))
                            inputText = ""
                            isLoading = true
                            coroutineScope.launch {
                                try {
                                    val res = ApiClient.service.chatWithAi(AiChatRequest(message = prompt))
                                    messages.add(ChatMessage("ai", res.reply))
                                } catch (e: Exception) {
                                    messages.add(ChatMessage("ai", "Błąd: ${e.localizedMessage}"))
                                } finally {
                                    isLoading = false
                                }
                            }
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Emerald600),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Filled.Send, contentDescription = "Wyślij", tint = Color.White)
                }
            }
        }
    }
}
