package com.example.maratonador.ui.lists

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import com.example.maratonador.R
import com.example.maratonador.data.auth.TraktAuthRepository
import com.example.maratonador.data.model.TraktCreateListRequest
import com.example.maratonador.data.model.TraktList
import com.example.maratonador.data.remote.TraktClient
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

object NewListDialog {

    fun show(
        context: Context,
        scope: CoroutineScope,
        onCreated: (TraktList) -> Unit,
    ) {
        val auth = TraktAuthRepository(context.applicationContext)
        val content = LayoutInflater.from(context).inflate(R.layout.dialog_new_list, null)
        val nameLayout = content.findViewById<TextInputLayout>(R.id.til_list_name)
        val nameInput = content.findViewById<TextInputEditText>(R.id.et_list_name)
        val descriptionInput = content.findViewById<TextInputEditText>(R.id.et_list_description)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.lists_new_list)
            .setView(content)
            .setNegativeButton(R.string.lists_cancel, null)
            .setPositiveButton(R.string.lists_create, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { button ->
                val name = nameInput.text?.toString().orEmpty().trim()
                if (name.isEmpty()) {
                    nameLayout.error = context.getString(R.string.lists_name_required)
                    return@setOnClickListener
                }
                nameLayout.error = null
                button.isEnabled = false
                create(
                    context, scope, auth, name,
                    descriptionInput.text?.toString().orEmpty().trim(),
                    dialog, button, onCreated,
                )
            }
        }
        dialog.show()
    }

    private fun create(
        context: Context,
        scope: CoroutineScope,
        auth: TraktAuthRepository,
        name: String,
        description: String,
        dialog: AlertDialog,
        button: View,
        onCreated: (TraktList) -> Unit,
    ) {
        scope.launch {
            val token = auth.validAccessToken()
            if (token == null) {
                toast(context, context.getString(R.string.lists_sign_in_required))
                button.isEnabled = true
                return@launch
            }
            try {
                val created = TraktClient.api.createList(
                    "Bearer $token",
                    TraktCreateListRequest(name = name, description = description.ifEmpty { null }),
                )
                dialog.dismiss()
                toast(context, context.getString(R.string.lists_created))
                onCreated(created)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                button.isEnabled = true
                toast(
                    context,
                    context.getString(
                        R.string.lists_create_error,
                        error.localizedMessage ?: error.javaClass.simpleName,
                    ),
                )
            }
        }
    }

    private fun toast(context: Context, message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }
}
