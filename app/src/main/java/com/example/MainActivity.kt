package com.example

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.hardware.input.InputManager
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.InputDevice
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {

    private lateinit var prefs: SharedPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefs = getSharedPreferences("gamepad_cursor_prefs", Context.MODE_PRIVATE)

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color(0xFF12131C) // Elegant cosmic slate dark background
                ) { innerPadding ->
                    MainScreen(
                        modifier = Modifier.padding(innerPadding),
                        prefs = prefs
                    )
                }
            }
        }
    }
}

@Composable
fun MainScreen(modifier: Modifier = Modifier, prefs: SharedPreferences) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Live state hookups
    var isServiceActive by remember { mutableStateOf(false) }
    var connectedGamepadName by remember { mutableStateOf<String?>(null) }

    // Settings state
    var cursorSpeed by remember { mutableStateOf(prefs.getFloat("cursor_speed", 12f)) }
    var cursorColorHex by remember { mutableStateOf(prefs.getString("cursor_color", "#00E676") ?: "#00E676") }

    // Available vibrant cursor colors
    val colorOptions = listOf(
        ColorOption("#00E676", "Салатовый"),
        ColorOption("#FF1744", "Алый"),
        ColorOption("#29B6F6", "Небесный"),
        ColorOption("#FFEA00", "Желтый"),
        ColorOption("#E040FB", "Сиреневый")
    )

    // Check service and controller status helper
    fun updateSystemStates() {
        isServiceActive = checkAccessibilityServiceActive(context)
        connectedGamepadName = getConnectedGamepadName(context)
    }

    // Check on launch and on resume
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateSystemStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Register active listener for hardware additions/removals
    LaunchedEffect(Unit) {
        val inputManager = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                updateSystemStates()
            }
            override fun onInputDeviceRemoved(deviceId: Int) {
                updateSystemStates()
            }
            override fun onInputDeviceChanged(deviceId: Int) {
                updateSystemStates()
            }
        }
        inputManager.registerInputDeviceListener(listener, null)
        updateSystemStates()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // App Header
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Gamepad Cursor",
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Управление курсором с геймпада 8BitDo Lite SE",
            fontSize = 14.sp,
            color = Color(0xFF8A8F9E),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        // STATUS 1: Accessibility Service Setup Status Card
        StatusCard(
            isActive = isServiceActive,
            title = if (isServiceActive) "Служба активна" else "Служба выключена",
            description = if (isServiceActive) 
                "Фоновый курсор запущен и готов к работе в любом приложении."
            else 
                "Для работы курсора требуется включить службу в настройках спец. возможностей.",
            buttonText = if (isServiceActive) "Перейти в настройки" else "Включить в настройках",
            onButtonClick = {
                val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                context.startActivity(intent)
            },
            statusTag = "accessibility_status_card"
        )

        Spacer(modifier = Modifier.height(16.dp))

        // STATUS 2: Gamepad Support Connection Card
        GamepadStatusCard(
            gamepadName = connectedGamepadName,
            onRefresh = { updateSystemStates() }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // CONFIGURATION SECTION
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E202E)),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Настройки",
                        tint = Color(0xFF29B6F6),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Настройки курсора",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                // 1. Cursor Speed Config Slider
                Text(
                    text = "Скорость перемещения: ${cursorSpeed.toInt()}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFC5C8D4)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Slider(
                    value = cursorSpeed,
                    onValueChange = { newValue ->
                        cursorSpeed = newValue
                        prefs.edit().putFloat("cursor_speed", newValue).apply()
                    },
                    valueRange = 4f..30f,
                    modifier = Modifier.testTag("speed_slider")
                )

                Spacer(modifier = Modifier.height(20.dp))

                // 2. Cursor Color Config Grid
                Text(
                    text = "Цвет указателя",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color(0xFFC5C8D4),
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colorOptions.forEach { option ->
                        val isSelected = cursorColorHex.equals(option.hex, ignoreCase = true)
                        val circleColor = Color(android.graphics.Color.parseColor(option.hex))
                        val animatedBorderColor by animateColorAsState(
                            targetValue = if (isSelected) Color.White else Color.Transparent,
                            animationSpec = tween(durationMillis = 200)
                        )

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(circleColor)
                                .border(2.5.dp, animatedBorderColor, CircleShape)
                                .clickable {
                                    cursorColorHex = option.hex
                                    prefs.edit().putString("cursor_color", option.hex).apply()
                                }
                                .testTag("color_chip_${option.hex.substring(1)}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Выбран",
                                    tint = if (option.hex == "#FFEA00") Color.Black else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // PRESETS & HOW-TO GUIDE
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E202E)),
            shape = RoundedCornerShape(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Справка",
                        tint = Color(0xFF00E676),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Руководство пользователя",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                GuideStep(
                    stepNumber = "1",
                    text = "Подключите джойстик 8BitDo Lite SE по Bluetooth или через кабель к вашему Note 10 Lite."
                )
                Spacer(modifier = Modifier.height(10.dp))
                GuideStep(
                    stepNumber = "2",
                    text = "Включите службу в списке 'Установленные приложения' настроек спец. возможностей."
                )
                Spacer(modifier = Modifier.height(10.dp))
                GuideStep(
                    stepNumber = "3",
                    text = "Используйте стрелки D-Pad (Up, Down, Left, Right) для плавного перемещения круглого курсора."
                )
                Spacer(modifier = Modifier.height(10.dp))
                GuideStep(
                    stepNumber = "4",
                    text = "Используйте кнопку '-' (Минус) на джойстике для совершения быстрого клика / выбора под курсором."
                )
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
    }
}

@Composable
fun StatusCard(
    isActive: Boolean,
    title: String,
    description: String,
    buttonText: String,
    onButtonClick: () -> Unit,
    statusTag: String
) {
    val cardBg = if (isActive) Color(0xFF122C21) else Color(0xFF2C191E)
    val contentColor = if (isActive) Color(0xFF00E676) else Color(0xFFFF5252)
    val buttonBg = if (isActive) Color(0xFF00E676) else Color(0xFFFF5252)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(statusTag),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, contentColor.copy(alpha = 0.3f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isActive) Icons.Default.Check else Icons.Default.Warning,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = description,
                fontSize = 14.sp,
                color = Color(0xFFC5C8D4),
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onButtonClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonBg,
                    contentColor = if (isActive) Color.Black else Color.White
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .testTag("action_button_${statusTag}")
            ) {
                Text(text = buttonText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun GamepadStatusCard(
    gamepadName: String?,
    onRefresh: () -> Unit
) {
    val isConnected = gamepadName != null
    val cardBg = if (isConnected) Color(0xFF10283A) else Color(0xFF232535)
    val stateColor = if (isConnected) Color(0xFF29B6F6) else Color(0xFF8A8F9E)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gamepad_status_card"),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, stateColor.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(if (isConnected) Color(0xFF29B6F6) else Color(0xFF4C5061))
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Подключение джойстика",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = gamepadName ?: "Поиск джойстика 8BitDo...",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = stateColor
                )
            }

            IconButton(
                onClick = onRefresh,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.05f))
                    .testTag("refresh_gamepad_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = "Обновить статус",
                    tint = Color.White
                )
            }
        }
    }
}

@Composable
fun GuideStep(stepNumber: String, text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFF29B6F6).copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                color = Color(0xFF29B6F6),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = text,
            fontSize = 13.sp,
            color = Color(0xFFC5C8D4),
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f)
        )
    }
}

data class ColorOption(val hex: String, val name: String)

// Check if accessibility service is actively configured and authorized by system
private fun checkAccessibilityServiceActive(context: Context): Boolean {
    val service = ComponentName(context, GamepadAccessibilityService::class.java)
    val enabledSettings = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: ""
    val colonSplitter = TextUtils.SimpleStringSplitter(':')
    colonSplitter.setString(enabledSettings)
    while (colonSplitter.hasNext()) {
        val entry = colonSplitter.next()
        val component = ComponentName.unflattenFromString(entry)
        if (component != null && component == service) {
            return true
        }
    }
    return false
}

// Scans external input devices for Gamepad or Joystick source maps
private fun getConnectedGamepadName(context: Context): String? {
    val deviceIds = InputDevice.getDeviceIds()
    for (id in deviceIds) {
        val device = InputDevice.getDevice(id) ?: continue
        val sources = device.sources
        val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val isJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (isGamepad || isJoystick) {
            return device.name
        }
    }
    return null
}
