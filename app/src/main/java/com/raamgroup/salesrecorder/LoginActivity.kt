package com.raamgroup.salesrecorder

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import androidx.appcompat.app.AppCompatActivity

class LoginActivity : AppCompatActivity() {
    private lateinit var repo: SessionRepo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)
        repo = SessionRepo(applicationContext)

        findViewById<Button>(R.id.btnSave).setOnClickListener {
            val name = findViewById<EditText>(R.id.etName).text.toString().trim()
            if (name.isEmpty()) {
                findViewById<EditText>(R.id.etName).error = "Please enter your name"
                return@setOnClickListener
            }
            // Persist BEFORE navigation
            repo.setLoggedIn(name)

            startActivity(Intent(this, MainActivity::class.java))
            finish() // prevent back to login
        }
    }
}
