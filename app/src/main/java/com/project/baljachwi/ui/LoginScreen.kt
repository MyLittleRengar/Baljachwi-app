package com.project.baljachwi.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.project.baljachwi.data.remote.GoogleSignIn
import com.project.baljachwi.data.remote.Supabase
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import kotlinx.coroutines.launch

@Composable
fun LoginScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun submit(signUp: Boolean) {
        val e = email.trim()
        val p = password
        scope.launch {
            loading = true
            error = null
            try {
                val auth = Supabase.client.auth
                if (signUp) {
                    auth.signUpWith(Email) { this.email = e; this.password = p }
                } else {
                    auth.signInWith(Email) { this.email = e; this.password = p }
                }
            } catch (ex: Exception) {
                error = ex.message ?: "알 수 없는 오류가 발생했어요"
            } finally {
                loading = false
            }
        }
    }

    fun googleSignIn() {
        scope.launch {
            loading = true
            error = null
            try {
                GoogleSignIn.signIn(context)
            } catch (ex: GetCredentialCancellationException) {
                // 사용자가 직접 닫은 경우: 메시지 없이 넘어감
            } catch (ex: NoCredentialException) {
                error = "이 기기에 로그인할 구글 계정이 없어요. 설정에서 구글 계정을 추가해 주세요."
            } catch (ex: Exception) {
                error = ex.message ?: "구글 로그인에 실패했어요"
            } finally {
                loading = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("발자취", style = MaterialTheme.typography.headlineLarge)

        Button(
            enabled = !loading,
            onClick = { googleSignIn() },
            modifier = Modifier.fillMaxWidth().padding(top = 32.dp)
        ) { Text("Google로 계속하기") }

        HorizontalDivider(modifier = Modifier.padding(vertical = 24.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("이메일") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("비밀번호 (6자 이상)") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
        )
        error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp))
        }
        Button(
            enabled = !loading && email.isNotBlank() && password.length >= 6,
            onClick = { submit(signUp = false) },
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
        ) { Text(if (loading) "처리 중..." else "이메일로 로그인") }
    }
}