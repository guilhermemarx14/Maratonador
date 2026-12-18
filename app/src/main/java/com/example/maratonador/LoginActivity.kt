package com.example.maratonador

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.auth.TraktDeviceCodeResponse
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    private lateinit var repository: TraktAuthRepository
    private lateinit var loginButton: Button
    private lateinit var copyButton: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var errorText: TextView
    private lateinit var instructionsText: TextView
    private lateinit var codeText: TextView

    private var authJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContentView(R.layout.activity_login)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.login_root)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        repository = TraktAuthRepository(this)
        loginButton = findViewById(R.id.btn_login)
        copyButton = findViewById(R.id.btn_copy_code)
        progressBar = findViewById(R.id.login_progress)
        errorText = findViewById(R.id.tv_login_error)
        instructionsText = findViewById(R.id.tv_login_instructions)
        codeText = findViewById(R.id.tv_user_code)

        loginButton.setOnClickListener { startAuthorization() }
        copyButton.setOnClickListener { copyCode() }

        if (!repository.isConfigured) {
            showError(getString(R.string.login_not_configured))
            loginButton.isEnabled = false
        }
    }

    private fun startAuthorization() {
        authJob?.cancel()
        errorText.isVisible = false
        hideCode()
        setLoading(true)

        authJob = lifecycleScope.launch {
            val codes = repository.requestDeviceCode().getOrElse { error ->
                fail(error)
                return@launch
            }
            showCode(codes)
            repository.awaitDeviceAuthorization(codes)
                .onSuccess { openMain() }
                .onFailure { error -> fail(error) }
        }
    }

    private fun showCode(codes: TraktDeviceCodeResponse) {
        instructionsText.text = getString(R.string.login_instructions, codes.verificationUrl)
        instructionsText.isVisible = true
        codeText.text = codes.userCode
        codeText.isVisible = true
        copyButton.isVisible = true
    }

    private fun hideCode() {
        instructionsText.isVisible = false
        codeText.isVisible = false
        copyButton.isVisible = false
    }

    private fun copyCode() {
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText("trakt_code", codeText.text))
    }

    private fun fail(error: Throwable) {
        hideCode()
        setLoading(false)
        showError(
            getString(
                R.string.login_error,
                error.localizedMessage ?: error.javaClass.simpleName,
            ),
        )
    }

    private fun openMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun setLoading(loading: Boolean) {
        progressBar.isVisible = loading
        loginButton.isEnabled = !loading
    }

    private fun showError(message: String) {
        errorText.text = message
        errorText.isVisible = true
    }
}
