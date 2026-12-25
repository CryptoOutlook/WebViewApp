package com.example.webviewapp

import android.app.AlertDialog
import android.content.Context
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

// ┌──────────────────────────────────────────────────────────┐
// │  WORKER NAME & URL EDITOR POPUP                          │
// │  Lets you pick any of the 5 workers, give it a custom    │
// │  name (e.g. "Monitor"), and set its website link.        │
// └──────────────────────────────────────────────────────────┘
object UrlDialogHelper {

    fun show(
        context: Context,
        names: List<String>,
        urls: List<String>,
        preselectedSlot: Int = 0,
        onSaved: (slotIndex: Int, workerName: String, formattedUrl: String) -> Unit
    ) {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20), context.dp(12), context.dp(20), context.dp(8))
        }

        val nameInput = EditText(context).apply {
            hint = "Worker Name (e.g. Worker 01)"
            setText(names.getOrElse(preselectedSlot) { "Worker 01" })
        }

        val urlInput = EditText(context).apply {
            hint = "https://..."
            setText(urls.getOrElse(preselectedSlot) { "" })
        }

        val slotLabels = (0..4).map { idx ->
            "Slot ${idx + 1}: ${names.getOrElse(idx) { "Worker 0${idx + 1}" }}"
        }.toTypedArray()

        val slotSpinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                slotLabels
            )
            setSelection(preselectedSlot.coerceIn(0, 4))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    nameInput.setText(names.getOrElse(position) { "Worker 0${position + 1}" })
                    urlInput.setText(urls.getOrElse(position) { "" })
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        layout.addView(slotSpinner)
        layout.addView(nameInput)
        layout.addView(urlInput)

        AlertDialog.Builder(context)
            .setTitle("Configure Worker")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                var url = urlInput.text.toString().trim()
                val customName = nameInput.text.toString().trim()
                if (url.isNotEmpty()) {
                    // Automatically add https:// if the user forgot to type it
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://$url"
                    }
                    val slot = slotSpinner.selectedItemPosition
                    val finalName = customName.ifEmpty { "Worker ${String.format("%02d", slot + 1)}" }
                    onSaved(slot, finalName, url)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

