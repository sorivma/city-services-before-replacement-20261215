package ru.course.cityservices.ui.screen

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ru.course.cityservices.R
import ru.course.cityservices.ui.SessionUiState

@Composable
fun LoginScreen(state: SessionUiState, onLogin: (String, String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    fun login() {
        focus.clearFocus()
        onLogin(name, password)
    }
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(26.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.Start
        ) {
            Image(painterResource(R.drawable.ic_city), null,
                Modifier.size(64.dp).clip(RoundedCornerShape(18.dp)))
            Spacer(Modifier.height(20.dp))
            Text("Городские услуги", style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold)
            Text("Личный кабинет жителя", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
                name, { name = it }, Modifier.fillMaxWidth(),
                label = { Text("Имя пользователя") }, singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                enabled = !state.busy, shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                password, { password = it }, Modifier.fillMaxWidth(),
                label = { Text("Пароль") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { login() }),
                enabled = !state.busy, shape = RoundedCornerShape(14.dp)
            )
            state.error?.let { Text(it, Modifier.padding(top = 12.dp), color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(20.dp))
            Button(::login, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.busy) {
                Text(if (state.busy) "Подождите…" else "Войти")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { name = "RUT"; password = "RUT" },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !state.busy
            ) { Text("Заполнить для демонстрации") }
        }
    }
}
