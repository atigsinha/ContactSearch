package com.example.contactsearch

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class ContactAdapter(
    private var contacts: List<Contact>,
    private val onClick: (Contact) -> Unit
) : RecyclerView.Adapter<ContactAdapter.ContactVH>() {

    class ContactVH(view: View): RecyclerView.ViewHolder(view) {
        val tvName: TextView = view.findViewById(R.id.tvName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ContactVH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.contact_item, parent, false)
        return ContactVH(view)
    }

    override fun onBindViewHolder(holder: ContactVH, position: Int) {
        val c = contacts[position]
        holder.tvName.text = c.name
        holder.itemView.setOnClickListener { onClick(c) }
    }

    override fun getItemCount() = contacts.size

    fun update(newList: List<Contact>) {
        contacts = newList
        notifyDataSetChanged()
    }
}
