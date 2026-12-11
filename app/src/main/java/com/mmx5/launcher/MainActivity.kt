package com.mmx5.launcher

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.text.InputType
import android.widget.*
import java.io.File

data class Cheat(val name: String, val code: String, var on: Boolean)

class MainActivity : Activity() {
    private lateinit var prefs: SharedPreferences
    private lateinit var listBox: LinearLayout
    private lateinit var romInput: EditText
    private val cheats = mutableListOf<Cheat>()

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        prefs = getSharedPreferences("mmx5", MODE_PRIVATE)
        load()

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(40, 80, 40, 40) }
        setContentView(ScrollView(this).apply { addView(col) })

        col.addView(TextView(this).apply { text = "MEGA MAN X5 Launcher"; textSize = 24f })

        romInput = EditText(this).apply {
            hint = "Ruta del juego (.cue/.chd/.bin)"
            setText(prefs.getString("rom", "/storage/emulated/0/ROMs/mmx5.cue"))
        }
        col.addView(romInput)

        col.addView(Button(this).apply { text = "JUGAR"; setOnClickListener { play() } })
        col.addView(Button(this).apply {
            text = "Dar permiso de archivos (1 vez)"
            setOnClickListener {
                if (Build.VERSION.SDK_INT >= 30) startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName"))
                )
            }
        })

        col.addView(TextView(this).apply { text = "\nCÓDIGOS"; textSize = 20f })
        val nameIn = EditText(this).apply { hint = "Nombre (ej: Vida infinita)" }
        val codeIn = EditText(this).apply {
            hint = "Código (una línea por código)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        col.addView(nameIn); col.addView(codeIn)
        col.addView(Button(this).apply {
            text = "Agregar código"
            setOnClickListener {
                val n = nameIn.text.toString().trim(); val c = codeIn.text.toString().trim()
                if (n.isNotEmpty() && c.isNotEmpty()) {
                    cheats.add(Cheat(n, c, true)); save(); render()
                    nameIn.text.clear(); codeIn.text.clear()
                }
            }
        })
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(listBox)
        col.addView(Button(this).apply { text = "Exportar .cht"; setOnClickListener { export() } })
        render()
    }

    private fun render() {
        listBox.removeAllViews()
        cheats.forEachIndexed { i, ch ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(CheckBox(this).apply {
                text = ch.name; isChecked = ch.on
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setOnCheckedChangeListener { _, v -> ch.on = v; save() }
            })
            row.addView(Button(this).apply { text = "X"; setOnClickListener { cheats.removeAt(i); save(); render() } })
            listBox.addView(row)
        }
    }

    private fun play() {
        prefs.edit().putString("rom", romInput.text.toString()).apply()
        val pkg = listOf("com.retroarch.aarch64", "com.retroarch").firstOrNull {
            try { packageManager.getPackageInfo(it, 0); true } catch (e: Exception) { false }
        }
        if (pkg == null) { toast("Instala RetroArch primero"); return }
        try {
            val i = Intent().apply {
                component = ComponentName(pkg, "com.retroarch.browser.retroactivity.RetroActivityFuture")
                putExtra("ROM", romInput.text.toString())
                putExtra("LIBRETRO", "/data/data/$pkg/cores/swanstation_libretro_android.so")
                putExtra("CONFIGFILE", "/storage/emulated/0/Android/data/$pkg/files/retroarch.cfg")
                putExtra("QUITFOCUS", "")
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            startActivity(i)
        } catch (e: Exception) { toast("No se pudo abrir: ${e.message}") }
    }

    private fun export() {
        if (Build.VERSION.SDK_INT >= 30 && !Environment.isExternalStorageManager()) {
            toast("Primero da el permiso de archivos"); return
        }
        val dir = File(Environment.getExternalStorageDirectory(), "MMX5").apply { mkdirs() }
        val sb = StringBuilder("cheats = ${cheats.size}\n")
        cheats.forEachIndexed { i, c ->
            sb.append("cheat${i}_desc = \"${c.name}\"\n")
            sb.append("cheat${i}_code = \"${c.code.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString("+")}\"\n")
            sb.append("cheat${i}_enable = ${c.on}\n")
        }
        File(dir, "mmx5.cht").writeText(sb.toString())
        toast("Guardado en /MMX5/mmx5.cht")
    }

    private fun save() {
        prefs.edit().putString("cheats", cheats.joinToString("\u0001") { "${it.name}\u0002${it.code}\u0002${it.on}" }).apply()
    }

    private fun load() {
        cheats.clear()
        prefs.getString("cheats", "")!!.split("\u0001").filter { it.isNotEmpty() }.forEach {
            val p = it.split("\u0002")
            if (p.size == 3) cheats.add(Cheat(p[0], p[1], p[2].toBoolean()))
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
