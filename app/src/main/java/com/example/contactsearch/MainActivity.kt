package com.example.contactsearch

import android.Manifest
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import java.text.SimpleDateFormat
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: ContactAdapter
    private lateinit var searchBox: EditText
    private var allContacts: List<Contact> = emptyList()
    private var liveContacts: List<Contact> = emptyList()
    private val backupManager by lazy { BackupManager(application) }
    private val chooseBackupDirectory =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            if (uri == null) {
                Toast.makeText(this, R.string.backup_folder_cancelled, Toast.LENGTH_SHORT).show()
            } else if (backupManager.initializeBackupFeature(uri)) {
                Toast.makeText(this, R.string.backup_folder_selected, Toast.LENGTH_SHORT).show()
                ensureTodayBackupIfReady()
            } else {
                Toast.makeText(this, R.string.backup_folder_error, Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setSupportActionBar(findViewById<Toolbar>(R.id.toolbar))

        if (!backupManager.hasBackupPath()) {
            chooseBackupDirectory.launch(null)
        }

        // Setup RecyclerView and Adapter
        adapter = ContactAdapter(emptyList()) { contact -> showNumbersDialog(contact) }
        val recyclerView = findViewById<RecyclerView>(R.id.rvContacts)
        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // Setup Search Box with TextWatcher
        searchBox = findViewById(R.id.searchBox)
        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString()
                applySearch(query)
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
            R.id.action_search_backup -> {
                showBackupDatePicker()
                true
            }
            R.id.action_show_current_contacts -> {
                showCurrentContacts()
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
        liveContacts = list
        supportActionBar?.subtitle = null
        applySearch(searchBox.text.toString())
        ensureTodayBackupIfReady()
    }

    private fun ensureTodayBackupIfReady() {
        if (!backupManager.hasBackupPath() ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val success = backupManager.ensureTodayBackup()
            if (!success) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, R.string.manual_backup_error, Toast.LENGTH_SHORT)
                        .show()
                }
            }
        }
    }

    private fun triggerManualBackup() {
        lifecycleScope.launch(Dispatchers.IO) {
            val success = backupManager.triggerManualBackup(liveContacts)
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

    private fun showBackupDatePicker() {
        if (!backupManager.hasBackupPath()) {
            chooseBackupDirectory.launch(null)
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            val dates = backupManager.getAvailableBackupDates()
            withContext(Dispatchers.Main) {
                if (dates.isEmpty()) {
                    Toast.makeText(this@MainActivity, R.string.no_backups_found, Toast.LENGTH_LONG).show()
                    return@withContext
                }

                val displayDates = dates.map(::formatBackupDate)
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(R.string.select_backup_date)
                    .setItems(displayDates.toTypedArray()) { _, index ->
                        loadBackupContacts(dates[index])
                    }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun loadBackupContacts(date: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            val contacts = backupManager.loadBackupContacts(date)
            withContext(Dispatchers.Main) {
                if (contacts == null) {
                    Toast.makeText(this@MainActivity, R.string.backup_search_error, Toast.LENGTH_LONG).show()
                    return@withContext
                }

                allContacts = contacts
                supportActionBar?.subtitle = getString(R.string.backup_search_subtitle, formatBackupDate(date))
                applySearch(searchBox.text.toString())
            }
        }
    }

    private fun showCurrentContacts() {
        allContacts = liveContacts
        supportActionBar?.subtitle = null
        applySearch(searchBox.text.toString())
    }

    private fun applySearch(query: String) {
        val filtered = allContacts.filter { it.name.contains(query, ignoreCase = true) }
        adapter.update(filtered)
    }

    private fun formatBackupDate(date: String): String {
        val sourceFormat = SimpleDateFormat("yyyyMMdd", Locale.US).apply {
            isLenient = false
        }
        val displayFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
        return try {
            displayFormat.format(sourceFormat.parse(date)!!)
        } catch (e: java.text.ParseException) {
            date
        }
    }

    private fun showNumbersDialog(contact: Contact) {
        val numbers = contact.phoneNumbers?.toMutableList() ?: mutableListOf()

        if (contact.phoneNumbers == null) {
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