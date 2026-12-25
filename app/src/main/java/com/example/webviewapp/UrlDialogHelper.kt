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
// │  URL EDITOR POPUP                                        │
// │  Opens a clean popup window where you can pick any of    │
// │  the 5 nodes and type or paste a website link for it.    │
// └──────────────────────────────────────────────────────────┘
object UrlDialogHelper {

    fun show(
        context: Context,
        urls: List<String>,
        preselectedSlot: Int = 0,
        onUrlSaved: (slotIndex: Int, formattedUrl: String) -> Unit
    ) {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20), context.dp(12), context.dp(20), context.dp(8))
        }

        val urlInput = EditText(context).apply {
            hint = "https://..."
            setText(urls.getOrElse(preselectedSlot) { "" })
        }

        val slotSpinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Node #1", "Node #2", "Node #3", "Node #4", "Node #5")
            )
            setSelection(preselectedSlot.coerceIn(0, 4))
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    urlInput.setText(urls.getOrElse(position) { "" })
                }

                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }

        layout.addView(slotSpinner)
        layout.addView(urlInput)

        AlertDialog.Builder(context)
            .setTitle("Configure Node URL")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                var url = urlInput.text.toString().trim()
                if (url.isNotEmpty()) {
                    // Automatically add https:// if the user forgot to type it
                    if (!url.startsWith("http://") && !url.startsWith("https://")) {
                        url = "https://$url"
                    }
                    onUrlSaved(slotSpinner.selectedItemPosition, url)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}

