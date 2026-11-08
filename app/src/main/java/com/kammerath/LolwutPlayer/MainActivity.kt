package com.kammerath.LolwutPlayer

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kammerath.LolwutPlayer.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var historyStore: UrlHistoryStore
    private var isLaunchingPlayer = false
    private val historyAdapter = HistoryAdapter { url ->
        binding.urlInput.setText(url)
        play(url)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        historyStore = UrlHistoryStore(this)

        binding.historyList.layoutManager = LinearLayoutManager(this)
        binding.historyList.adapter = historyAdapter

        binding.playButton.setOnClickListener { play(binding.urlInput.text?.toString().orEmpty()) }
        binding.urlInput.setOnEditorActionListener { _, actionId, event ->
            val isEnter = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_GO || isEnter) {
                play(binding.urlInput.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }

        if (savedInstanceState == null) {
            historyStore.load().firstOrNull()?.let { binding.urlInput.setText(it) }
        }
    }

    override fun onResume() {
        super.onResume()
        isLaunchingPlayer = false
        showHistory(historyStore.load())
    }

    private fun play(input: String) {
        // The IME action and the Enter key event can both fire for a single press.
        if (isLaunchingPlayer) return
        val url = StreamUrl.normalize(input)
        if (url == null) {
            Toast.makeText(this, R.string.invalid_url, Toast.LENGTH_LONG).show()
            return
        }
        isLaunchingPlayer = true
        showHistory(historyStore.add(url))
        startActivity(PlayerActivity.intent(this, url))
    }

    private fun showHistory(urls: List<String>) {
        historyAdapter.submit(urls)
        binding.emptyHistory.isVisible = urls.isEmpty()
    }

    private class HistoryAdapter(
        private val onClick: (String) -> Unit,
    ) : RecyclerView.Adapter<HistoryAdapter.Holder>() {

        private var items: List<String> = emptyList()

        fun submit(urls: List<String>) {
            items = urls
            @Suppress("NotifyDataSetChanged") // At most 8 items.
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_history, parent, false) as TextView
            return Holder(view)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val url = items[position]
            holder.text.text = url
            holder.text.setOnClickListener { onClick(url) }
        }

        override fun getItemCount(): Int = items.size

        class Holder(val text: TextView) : RecyclerView.ViewHolder(text)
    }
}
