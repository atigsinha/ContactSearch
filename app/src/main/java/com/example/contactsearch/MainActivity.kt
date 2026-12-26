package com.example.contactsearch

import android.Manifest
import android.content.ActivityNotFoundException
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.ContactsContract
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.Menu
import android.view.MenuItem
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.contactsearch.manager.BackupManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: ContactAdapter
    private var allContacts: List<Contact> = emptyList()
    private val backupManager by lazy { BackupManager(application) }
    private val chooseBackupDirectory =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.backup_folder_cancelled, Toast.LENGTH_SHORT).show()
            } else if (backupManager.initializeBackupFeature(uri)) {
                Toast.makeText(this, R.string.backup_folder_selected, Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, R.string.backup_folder_error, Toast.LENGTH_LONG).show()
            }
        }

    private val restoreBackup =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.restore_cancelled, Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            val viewIntent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "text/vcard")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            try {
                startActivity(Intent.createChooser(viewIntent, getString(R.string.restore_contacts)))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, R.string.restore_error, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))

        if (!backupManager.hasBackupPath()) {
            chooseBackupDirectory.launch(null)
        } else {
            backupManager.ensureDailyBackupScheduled()
        }

        // Setup RecyclerView and Adapter
        adapter = ContactAdapter(emptyList()) { contact -> showNumbersDialog(contact) }
        val recyclerView = findViewById<RecyclerView>(R.id.rvContacts)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // Setup Search Box with TextWatcher
        val searchBox = findViewById<EditText>(R.id.searchBox)
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString()
                val filtered = allContacts.filter { it.name.contains(query, ignoreCase = true) }
                adapter.update(filtered)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Check and request permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_CONTACTS), 1)
        } else {
            loadContacts()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_manual_backup -> {
                if (backupManager.hasBackupPath()) {
                    triggerManualBackup()
                } else {
                    chooseBackupDirectory.launch(null)
                }
                true
            }
            R.id.action_choose_backup_folder -> {
                chooseBackupDirectory.launch(null)
                true
            }
            R.id.action_restore_contacts -> {
                requestRestore()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1 && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            loadContacts()
        }
    }

    private fun loadContacts() {
        val list = mutableListOf<Contact>()
        val cursor = contentResolver.query(
            ContactsContract.Contacts.CONTENT_URI,
            arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.LOOKUP_KEY
            ),
            null, null,
            ContactsContract.Contacts.DISPLAY_NAME_PRIMARY + " ASC"
        )

        cursor?.use {
            while (it.moveToNext()) {
                val id = it.getString(0)
                val name = it.getString(1)
                val lookupKey = it.getString(2)
                if (!name.isNullOrEmpty()) {
                    list.add(Contact(id, name, lookupKey))
                }
            }
        }

        allContacts = list
        adapter.update(allContacts)
    }

    private fun triggerManualBackup() {
        lifecycleScope.launch(Dispatchers.IO) {
            val success = backupManager.triggerManualBackup(allContacts)
            withContext(Dispatchers.Main) {
                val message = if (success) {
                    R.string.manual_backup_success
                } else {
                    R.string.manual_backup_error
                }
                Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun requestRestore() {
        restoreBackup.launch(arrayOf("text/vcard", "text/x-vcard"))
    }

    private fun showNumbersDialog(contact: Contact) {
        val numbers = mutableListOf<String>()

        val cursor = contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
            arrayOf(contact.id),
            null
        )

        cursor?.use {
            while (it.moveToNext()) {
                val number = it.getString(0)
                if (!number.isNullOrEmpty()) {
                    numbers.add(number)
                }
            }
        }

        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_numbers, null)
        dialogView.findViewById<TextView>(R.id.tvContactName).text = contact.name

        val listView = dialogView.findViewById<ListView>(R.id.lvNumbers)
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, numbers)
        listView.adapter = adapter

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setNegativeButton("Close", null)
            .create()

        listView.setOnItemClickListener { _, _, position, _ ->
            val number = numbers[position]
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Phone Number", number))
            dialog.dismiss()
        }

        dialog.show()
    }
}