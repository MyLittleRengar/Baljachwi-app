package com.project.baljachwi.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.baljachwi.data.remote.ReflectionDto
import com.project.baljachwi.data.remote.ReflectionRepo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

/** 글에서 찾은 단어를 굵게 표시한다 (대소문자 구분 없음) */
private fun highlight(text: String, term: String, background: Color): AnnotatedString = buildAnnotatedString {
    val t = term.trim()
    if (t.isEmpty()) {
        append(text)
        return@buildAnnotatedString
    }
    var i = 0
    while (i < text.length) {
        val idx = text.indexOf(t, i, ignoreCase = true)
        if (idx < 0) {
            append(text.substring(i))
            break
        }
        append(text.substring(i, idx))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = background)) {
            append(text.substring(idx, idx + t.length))
        }
        i = idx + t.length
    }
}

/**
 * 회고 검색. 단어(글에서 찾기)와 기분으로 전체 기간의 회고를 찾고, 결과를 누르면 그 날짜로 이동한다.
 * 기기에 저장된 회고에서 찾으므로 오프라인에서도 동작한다.
 * refreshKey가 바뀌면(회고를 저장·삭제하면) 결과를 다시 찾는다.
 */
@Composable
fun ReflectSearchSection(refreshKey: Any, onPick: (LocalDate) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    var mood by rememberSaveable { mutableStateOf<Int?>(null) }
    var results by remember { mutableStateOf<List<ReflectionDto>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    val active = query.isNotBlank() || mood != null

    // 입력이 멈추고 0.3초 뒤에 검색한다
    LaunchedEffect(query, mood, refreshKey) {
        if (!active) {
            results = emptyList()
            searching = false
            return@LaunchedEffect
        }
        searching = true
        delay(300.milliseconds)
        results = try {
            ReflectionRepo.search(query, mood)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        searching = false
    }

    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("회고 검색", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = query,
            onValueChange = { query = it.take(50) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("회고에서 찾을 단어") },
            trailingIcon = {
                if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("지우기") }
            }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MOODS.forEach { m ->
                FilterChip(
                    selected = mood == m.value,
                    onClick = { mood = if (mood == m.value) null else m.value },
                    label = { Text(m.emoji) }
                )
            }
        }

        when {
            !active -> Text(
                "단어를 입력하거나 기분을 골라 전체 기간의 회고를 찾아보세요. 인터넷이 없어도 검색돼요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            searching -> Text(
                "검색 중...",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            results.isEmpty() -> Text(
                "검색 결과가 없어요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            else -> {
                Text(
                    "${results.size}건" +
                            (if (results.size >= ReflectionRepo.SEARCH_LIMIT) " (최신 ${ReflectionRepo.SEARCH_LIMIT}건까지 표시)" else ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                results.forEach { r ->
                    val date = LocalDate.parse(r.day)
                    val m = MOODS.firstOrNull { it.value == r.mood }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onPick(date) }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(m?.emoji ?: "·", fontSize = 18.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                "${date.year}년 ${date.format(DAY_FORMAT)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            Text(
                                highlight(r.body.ifBlank { "(기분만 기록)" }, query, cs.tertiaryContainer),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (r.emotions.isNotEmpty()) {
                            Text(
                                r.emotions.mapNotNull { k -> EMOTIONS.firstOrNull { it.key == k }?.emoji }
                                    .joinToString(""),
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}