package com.kammerath.LolwutPlayer

import android.os.Bundle
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.kammerath.LolwutPlayer.databinding.ActivityMainBinding
import com.kammerath.LolwutPlayer.databinding.ItemExampleBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var historyStore: UrlHistoryStore
    private lateinit var examples: List<M3uChannel>
    private var isLaunchingPlayer = false
    private val urlAdapter = UrlListAdapter { url ->
        binding.urlInput.setText(url)
        play(url)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        historyStore = UrlHistoryStore(this)
        examples = resources.openRawResource(R.raw.examples).bufferedReader().use {
            M3uPlaylist.parseChannels(it.readText())
        }

        binding.urlList.layoutManager = LinearLayoutManager(this)
        binding.urlList.adapter = urlAdapter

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
        showUrls(historyStore.load())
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
        showUrls(historyStore.add(url))
        startActivity(PlayerActivity.intent(this, url))
    }

    private fun showUrls(history: List<String>) {
        urlAdapter.submit(buildList {
            add(Row.Header(R.string.recent_urls))
            if (history.isEmpty()) add(Row.Empty(R.string.no_recent_urls))
            history.forEach { add(Row.Recent(it)) }
            if (examples.isNotEmpty()) {
                add(Row.Header(R.string.examples))
                examples.forEach { add(Row.Example(it)) }
            }
        })
    }

    private sealed interface Row {
        data class Header(@StringRes val text: Int) : Row
        data class Empty(@StringRes val text: Int) : Row
        data class Recent(val url: String) : Row
        data class Example(val channel: M3uChannel) : Row
    }

    private class UrlListAdapter(
        private val onClick: (String) -> Unit,
    ) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

        private var rows: List<Row> = emptyList()

        fun submit(newRows: List<Row>) {
            rows = newRows
            @Suppress("NotifyDataSetChanged") // Small, static list.
            notifyDataSetChanged()
        }

        override fun getItemViewType(position: Int): Int = when (rows[position]) {
            is Row.Header -> R.layout.item_header
            is Row.Empty -> R.layout.item_empty
            is Row.Recent -> R.layout.item_history
            is Row.Example -> R.layout.item_example
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(viewType, parent, false)
            return object : RecyclerView.ViewHolder(view) {}
        }

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
            val view = holder.itemView
            when (val row = rows[position]) {
                is Row.Header -> (view as TextView).setText(row.text)
                is Row.Empty -> (view as TextView).setText(row.text)
                is Row.Recent -> {
                    (view as TextView).text = row.url
                    view.setOnClickListener { onClick(row.url) }
                }
                is Row.Example -> {
                    val item = ItemExampleBinding.bind(view)
                    item.name.text = row.channel.name
                    item.url.text = row.channel.url
                    view.setOnClickListener { onClick(row.channel.url) }
                }
            }
        }

        override fun getItemCount(): Int = rows.size
    }
}
