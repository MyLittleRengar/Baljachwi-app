package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.baljachwi.data.remote.Chagok
import com.project.baljachwi.data.remote.ChagokRepo
import com.project.baljachwi.data.remote.ChagokTx
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.mfa.AuthenticatorAssuranceLevel
import io.github.jan.supabase.auth.mfa.MfaStatus
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun won(n: Long) = String.format(Locale.KOREA, "%,d원", n)

/**
 * 세션이 없을 때 `auth.mfa.status`를 바로 읽으면 "Current session is null" 예외가 나므로
 * 인증된 세션의 JWT로만 MFA 상태를 계산한다.
 */
private fun mfaStatusOf(auth: Auth, sessionStatus: SessionStatus): MfaStatus {
    if (sessionStatus !is SessionStatus.Authenticated) {
        return MfaStatus(enabled = false, active = false)
    }
    val (current, next) = auth.mfa.getAuthenticatorAssuranceLevel(sessionStatus.session.accessToken)
    return MfaStatus(
        enabled = next == AuthenticatorAssuranceLevel.AAL2,
        active = current == AuthenticatorAssuranceLevel.AAL2
    )
}

/** 가계부에 로그인·2단계 인증까지 끝나 지출을 읽을 수 있는 상태인지 */
@Composable
fun rememberChagokReady(): Boolean {
    if (!Chagok.configured) return false
    val auth = remember { Chagok.client.auth }
    val sessionStatus by auth.sessionStatus.collectAsState()
    val mfaStatus = remember(auth, sessionStatus) { mfaStatusOf(auth, sessionStatus) }
    return sessionStatus is SessionStatus.Authenticated && !(mfaStatus.enabled && !mfaStatus.active)
}

/** 회고 화면의 "이 날의 지출". 가계부에 로그인·2단계 인증이 되어 있어야 보인다 */
@Composable
fun DaySpendingSection(day: LocalDate) {
    val cs = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("이 날의 지출", style = MaterialTheme.typography.titleMedium)
        if (!Chagok.configured) {
            Text(
                "가계부 연결 설정(local.properties의 CHAGOK_URL, CHAGOK_KEY)이 아직 없어요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        } else {
            ChagokContent(day)
        }
    }
}

@Composable
private fun ChagokContent(day: LocalDate) {
    val cs = MaterialTheme.colorScheme
    val auth = remember { Chagok.client.auth }
    val sessionStatus by auth.sessionStatus.collectAsState()
    val mfaStatus = remember(auth, sessionStatus) { mfaStatusOf(auth, sessionStatus) }

    when {
        sessionStatus is SessionStatus.Initializing -> Text(
            "확인 중...",
            style = MaterialTheme.typography.bodySmall,
            color = cs.onSurfaceVariant
        )
        sessionStatus !is SessionStatus.Authenticated -> ChagokLoginForm()
        mfaStatus.enabled && !mfaStatus.active -> ChagokMfaForm()
        else -> SpendingList(day)
    }
}

@Composable
private fun ChagokLoginForm() {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "가계부를 연결하면 지출도 함께 보여요. 한 번 로그인하면 이 기기에서는 유지돼요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = email,
            onValueChange = { email = it.trim() },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("가계부 이메일") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("가계부 비밀번호") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
        )
        Button(
            onClick = {
                busy = true
                message = null
                scope.launch {
                    try {
                        Chagok.client.auth.signInWith(Email) {
                            this.email = email
                            this.password = password
                        }
                        password = ""
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        message = "이메일 또는 비밀번호가 맞지 않거나, 인터넷 연결에 문제가 있어요"
                    }
                    busy = false
                }
            },
            enabled = !busy && email.isNotBlank() && password.isNotEmpty(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "확인 중..." else "가계부 연결") }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ChagokMfaForm() {
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "가계부 인증 앱에 표시된 6자리 코드를 입력해 주세요.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = code,
            onValueChange = { code = it.filter { c -> c.isDigit() }.take(6) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("인증 코드") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
        )
        Button(
            onClick = {
                busy = true
                message = null
                scope.launch {
                    try {
                        val factor = Chagok.client.auth.mfa.verifiedFactors.firstOrNull()
                            ?: throw IllegalStateException("연결된 인증 앱이 없어요")
                        Chagok.client.auth.mfa.createChallengeAndVerify(factor.id, code)
                        code = ""
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        code = ""
                        message = "코드가 맞지 않아요. 인증 앱의 최신 6자리를 입력해 주세요"
                    }
                    busy = false
                }
            },
            enabled = !busy && code.length == 6,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "확인 중..." else "확인") }
        message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = { scope.launch { Chagok.client.auth.signOut() } }) { Text("다른 계정으로 로그인") }
    }
}

@Composable
private fun SpendingList(day: LocalDate) {
    val cs = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val zone = remember { ZoneId.systemDefault() }
    val timeFormat = remember { DateTimeFormatter.ofPattern("HH:mm", Locale.KOREA) }

    var txs by remember { mutableStateOf<List<ChagokTx>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(day) {
        loaded = false
        try {
            txs = ChagokRepo.day(day)
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            error = "지출은 인터넷에 연결되어 있어야 볼 수 있어요"
        }
        loaded = true
    }

    val shown = txs.filter { it.type != "transfer" }
    val expense = txs.filter { it.type == "expense" }.sumOf { it.amount }
    val income = txs.filter { it.type == "income" }.sumOf { it.amount }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        when {
            !loaded -> Text(
                "불러오는 중...",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            error != null -> Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = cs.error)
            shown.isEmpty() -> Text(
                "이 날은 거래가 없어요.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
            else -> {
                Text(
                    buildString {
                        append("지출 ${won(expense)}")
                        if (income > 0) append("  ·  수입 ${won(income)}")
                        append("  ·  ${shown.size}건")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
                shown.forEach { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t.categories?.emoji ?: "·", fontSize = 18.sp)
                        Column(Modifier.weight(1f)) {
                            Text(
                                t.merchant?.ifBlank { "(이름 없음)" } ?: "(이름 없음)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "${t.categories?.name?.ifBlank { null } ?: "미분류"} · " +
                                        Instant.ofEpochMilli(t.epochMs).atZone(zone).format(timeFormat),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Text(
                            (if (t.type == "income") "+" else "-") + won(t.amount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (t.type == "income") cs.primary else cs.onSurface
                        )
                    }
                }
            }
        }
        TextButton(onClick = { scope.launch { Chagok.client.auth.signOut() } }) { Text("가계부 연결 해제") }
    }
}