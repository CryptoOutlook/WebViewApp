package com.example.webviewapp

import android.app.AlertDialog
import android.content.Context
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner

/**
 * Displays a dialog allowing the user to assign or edit a URL for any of the 5 node slots.
 */
object UrlDialogHelper {

    fun show(
        context: Context,
        currentUrls: List<String>,
        preselectedSlot: Int = 0,
        onUrlSaved: (slotIndex: Int, formattedUrl: String) -> Unit
    ) {
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(context.dp(20), context.dp(12), context.dp(20), context.dp(8))
        }

        val slotSpinner = Spinner(context).apply {
            adapter = ArrayAdapter(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf("Node #1", "Node #2", "Node #3", "Node #4", "Node #5")
            )
            setSelection(preselectedSlot.coerceIn(0, currentUrls.lastIndex))
        }

        val urlInput = EditText(context).apply {
            hint = "https://..."
            setText(currentUrls.getOrElse(preselectedSlot) { "" })
            setSelection(text.length)
        }

        // Update the input box when the user switches slots in the dropdown
        slotSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, pos: Int, id: Long) {
                val existing = currentUrls.getOrElse(pos) { "" }
                urlInput.setText(existing)
                urlInput.setSelection(existing.length)
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        layout.addView(slotSpinner)
        layout.addView(urlInput)

        AlertDialog.Builder(context)
            .setTitle("Configure Node URL")
            .setView(layout)
            .setPositiveButton("Save") { _, _ ->
                var url = urlInput.text.toString().trim()
                if (url.isNotEmpty()) {
                    // Ensure the URL has a valid HTTP/HTTPS scheme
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

