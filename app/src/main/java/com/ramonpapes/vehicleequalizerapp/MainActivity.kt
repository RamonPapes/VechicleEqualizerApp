package com.ramonpapes.vehicleequalizerapp

import android.content.ContentValues.TAG
import android.os.Bundle
import android.widget.SeekBar
import android.widget.Button
import android.widget.TextView
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

import android.content.SharedPreferences // Importa para gerenciar preferências
import android.content.res.Configuration // Importa para verificar o modo atual
import androidx.appcompat.app.AppCompatDelegate // Importa para alternar o modo

class MainActivity : AppCompatActivity() {

    private lateinit var bassSeekBar: SeekBar
    private lateinit var midSeekBar: SeekBar
    private lateinit var trebleSeekBar: SeekBar

    private lateinit var speedLabel: TextView
    private lateinit var readSpeedButton: Button

    private lateinit var canVolumeLabel: TextView
    private lateinit var sendCanVolumeButton: Button

    private lateinit var temperatureLabel: TextView
    private lateinit var readTemperatureButton: Button

    private lateinit var fuelLabel: TextView
    private lateinit var readFuelButton: Button

    // Adicionado para o exemplo de calibração
    private lateinit var calibrateButton: Button
    private lateinit var calibrateStatusLabel: TextView

    // Variáveis para o modo diurno/noturno
    private lateinit var toggleThemeButton: Button
    private lateinit var sharedPreferences: SharedPreferences

    private val speedSensorSimulator = VehicleSensorSimulator("Velocidade")
    private val temperatureSensorSimulator = VehicleSensorSimulator("Temperatura Externa")
    private val fuelSensorSimulator = VehicleSensorSimulator("Nível Combustível")
    private val vehicleCanBusSimulator = VehicleCanBusSimulator()
    private val activityScope = CoroutineScope(Dispatchers.Main)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Passo 1: Carrega a preferência de tema salva antes de setContentView()
        sharedPreferences = getSharedPreferences("theme_prefs", MODE_PRIVATE)
        val savedTheme = sharedPreferences.getInt("theme_mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        AppCompatDelegate.setDefaultNightMode(savedTheme)

        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // Equalizador
        bassSeekBar = findViewById(R.id.bassSeekBar)
        midSeekBar = findViewById(R.id.midSeekBar)
        trebleSeekBar = findViewById(R.id.trebleSeekBar)

        // Velocidade
        speedLabel = findViewById(R.id.speedLabel)
        readSpeedButton = findViewById(R.id.readSpeedButton)

        // Volume CAN
        canVolumeLabel = findViewById(R.id.canVolumeLabel)
        sendCanVolumeButton = findViewById(R.id.sendCanVolumeButton)

        // Temperatura
        temperatureLabel = findViewById(R.id.speedLabel2)
        readTemperatureButton = findViewById(R.id.readSpeedButton2)

        // Combustível
        fuelLabel = findViewById(R.id.speedLabel3)
        readFuelButton = findViewById(R.id.sendCanVolumeButton2)

        // Exemplo de calibração
        calibrateButton = findViewById(R.id.calibrateButton)
        calibrateStatusLabel = findViewById(R.id.calibrateStatusLabel)

        // Botão para alternar o tema
        toggleThemeButton = findViewById(R.id.toggleThemeButton)

        // Implementação da lógica do botão
        toggleThemeButton.setOnClickListener {
            val currentNightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK

            val newMode = if (currentNightMode == Configuration.UI_MODE_NIGHT_YES) {
                AppCompatDelegate.MODE_NIGHT_NO
            } else {
                AppCompatDelegate.MODE_NIGHT_YES
            }

            AppCompatDelegate.setDefaultNightMode(newMode)
            sharedPreferences.edit().putInt("theme_mode", newMode).apply()
        }

        // Lê a velocidade
        readSpeedButton.setOnClickListener {
            val currentSpeed = speedSensorSimulator.readSensorData()
            speedLabel.text = "Velocidade Atual: $currentSpeed km/h"
            Log.d(TAG, "Velocidade lida: $currentSpeed km/h")
        }

        // Lê temperatura
        readTemperatureButton.setOnClickListener {
            val currentTemp = temperatureSensorSimulator.readSensorData()
            temperatureLabel.text = "Temperatura: $currentTemp ºC"
            Log.d(TAG, "Temperatura lida: $currentTemp ºC")
        }

        // Simula nível de combustível
        readFuelButton.setOnClickListener {
            val fuelLevel = fuelSensorSimulator.readSensorData()
            fuelLabel.text = "Gasolina: $fuelLevel%"
            Log.d(TAG, "Nível de combustível lido: $fuelLevel%")
        }

        // Simula o volume CAN
        sendCanVolumeButton.setOnClickListener {
            val randomVolume = (0..100).random()
            val message = CanMessage(id = 0x123, data = byteArrayOf(randomVolume.toByte()))
            vehicleCanBusSimulator.sendMessage(message)
        }

        // Chama a função de calibração na corrotina para não travar a UI
        calibrateButton.setOnClickListener {
            calibrateStatusLabel.text = "Status: Calibrando..."
            activityScope.launch(Dispatchers.Default) {
                speedSensorSimulator.calibrateSensor()
                launch(Dispatchers.Main) {
                    calibrateStatusLabel.text = "Status: Calibração Concluída."
                }
            }
        }

        // Recebe volume CAN
        activityScope.launch {
            vehicleCanBusSimulator.canMessageFlow.collect { message ->
                if (message.id == 0x123 && message.data.isNotEmpty()) {
                    val volume = message.data[0].toInt() and 0xFF
                    canVolumeLabel.text = "Volume CAN: $volume"
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        vehicleCanBusSimulator.stopSimulator()
        activityScope.cancel()
    }
}