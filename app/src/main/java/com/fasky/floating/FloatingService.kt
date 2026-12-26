package com.fasky.floating

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import android.text.InputType
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.*

class FloatingService : Service() {
    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null
    private val prefs by lazy { getSharedPreferences("fasky", MODE_PRIVATE) }
    private val purple = 0xFF8B5CF6.toInt()
    private val cyan = 0xFF38BDF8.toInt()

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        createChannel()
        val notification = Notification.Builder(this, "fasky")
            .setContentTitle("Fasky aktif").setContentText("Floating panel siap digunakan")
            .setSmallIcon(android.R.drawable.ic_menu_view).setOngoing(true).build()
        startForeground(41, notification)
        showBubble()
    }
    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("fasky", "Fasky Floating", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
    private fun params(): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; x = 18; y = 260 }
    }
    private fun bg(color: Int, radius: Float = 22f) = GradientDrawable().apply {
        setColor(color); cornerRadius = radius; setStroke(1, 0x55FFFFFF)
    }
    private fun showBubble() {
        val b = TextView(this).apply {
            text = "FASKY"; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER; setPadding(8,0,8,0)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(purple, cyan)).apply { cornerRadius = 16f; setStroke(2, 0x66FFFFFF) }
            elevation = 12f
        }
        val density = resources.displayMetrics.density
        val bubbleWidth = (82 * density).toInt()
        val bubbleHeight = (48 * density).toInt()
        val p = params().apply { width = bubbleWidth; height = bubbleHeight }
        b.setOnTouchListener(object : View.OnTouchListener {
            var sx=0f; var sy=0f; var ox=0; var oy=0; var moved=false
            override fun onTouch(v: View, e: MotionEvent): Boolean {
                when(e.action) {
                    MotionEvent.ACTION_DOWN -> { sx=e.rawX; sy=e.rawY; ox=p.x; oy=p.y; moved=false; return true }
                    MotionEvent.ACTION_MOVE -> { val dx=(e.rawX-sx).toInt(); val dy=(e.rawY-sy).toInt(); if(kotlin.math.abs(dx)+kotlin.math.abs(dy)>7)moved=true
                        p.x=(ox+dx).coerceIn(0, resources.displayMetrics.widthPixels-bubbleWidth); p.y=(oy+dy).coerceIn(0, resources.displayMetrics.heightPixels-bubbleHeight-32); wm.updateViewLayout(b,p); return true }
                    MotionEvent.ACTION_UP -> { if(!moved) togglePanel(); return true }
                }; return false
            }
        })
        bubble=b; wm.addView(b,p)
    }
    private fun togglePanel() { if(panel == null) showPanel() else hidePanel() }
    private fun hidePanel() { try { panel?.let { wm.removeView(it) } } catch (_: Exception) {}; panel=null }
    private fun showPanel() {
        val box = LinearLayout(this).apply {
            orientation=LinearLayout.VERTICAL; setPadding(16,16,16,16); background=bg(0xF01B1938.toInt(), 28f); elevation=18f
        }
        val density = resources.displayMetrics.density
        val panelWidth=(resources.displayMetrics.widthPixels*0.92f).toInt().coerceAtMost((390*density).toInt())
        val head=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL }
        head.addView(label("✦ FASKY",18f,0xFFEDE9FE.toInt()), LinearLayout.LayoutParams(0,-2,1f))
        head.addView(action("×") { hidePanel() })
        box.addView(head)
        val clock=label("",27f,0xFFFFFFFF.toInt()); box.addView(clock)
        val date=label("",12f,0xFFB9B4D0.toInt()); box.addView(date)
        val handler=android.os.Handler(mainLooper)
        val tick=object:Runnable { override fun run() { val now=Date(); clock.text=SimpleDateFormat("HH:mm:ss",Locale("id","ID")).format(now); date.text=SimpleDateFormat("EEEE, d MMMM yyyy",Locale("id","ID")).format(now); handler.postDelayed(this,1000) } }
        handler.post(tick)
        box.addView(label("PINTASAN",11f,0xFFB8A7F5.toInt()))
        val linkColumn=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        fun renderLinks() {
            linkColumn.removeAllViews()
            val items=readLinks()
            for (index in 0 until items.length()) {
                val item=items.optJSONObject(index) ?: continue
                val itemName=item.optString("name")
                val itemUrl=item.optString("url")
                val row=LinearLayout(this).apply { gravity=Gravity.CENTER_VERTICAL; background=bg(0x332F2B55.toInt(),14f); setPadding(10,3,6,3) }
                row.addView(label("↗  "+itemName,14f,Color.WHITE),LinearLayout.LayoutParams(0,48,1f))
                row.addView(action("Buka") { openLink(itemUrl) })
                row.addView(action("⋮") {
                    AlertDialog.Builder(this@FloatingService).setItems(arrayOf("Buka","Hapus")) { _,which ->
                        if(which==0) openLink(itemUrl) else {
                            val all=readLinks()
                            val arr=JSONArray()
                            for(i in 0 until all.length()) {
                                val existing=all.optJSONObject(i) ?: continue
                                if(existing.optString("url") != itemUrl) arr.put(existing)
                            }
                            prefs.edit().putString("links",arr.toString()).apply()
                            renderLinks()
                        }
                    }.show()
                })
                linkColumn.addView(row)
            }
        }
        renderLinks()
        box.addView(linkColumn)
        box.addView(action("+ Tambah pintasan") { addLink { renderLinks() } })
        box.addView(label("CLONE MASTER",11f,0xFFB8A7F5.toInt()))
        box.addView(label("Pilih platform, lalu pilih aplikasi clone yang terpasang dan mendukung tautannya.",12f,0xFFD8D3EA.toInt()))
        val platformPicker = Spinner(this).apply {
            adapter = ArrayAdapter(this@FloatingService, android.R.layout.simple_spinner_dropdown_item,
                listOf("TikTok", "Instagram"))
        }
        box.addView(platformPicker)
        val clonePicker = Spinner(this)
        box.addView(clonePicker)
        val targetUrl = EditText(this).apply {
            hint = "Tempel tautan profil / video"
            setTextColor(Color.WHITE); setHintTextColor(0xFF9993B7.toInt())
            textSize = 13f; inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            background = bg(0xAA0B0A1C.toInt(),14f); setPadding(12,10,12,10)
        }
        box.addView(targetUrl)
        data class CloneTarget(val label: String, val packageName: String, val activityName: String)
        var availableTargets: List<CloneTarget> = emptyList()
        fun loadCloneTargets(platform: String) {
            val sampleUrl = if (platform == "TikTok") "https://www.tiktok.com/" else "https://www.instagram.com/"
            val viewIntent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(sampleUrl))
            val resolved = try {
                if (Build.VERSION.SDK_INT >= 33) packageManager.queryIntentActivities(viewIntent,
                    android.content.pm.PackageManager.ResolveInfoFlags.of(android.content.pm.PackageManager.MATCH_DEFAULT_ONLY.toLong()))
                else packageManager.queryIntentActivities(viewIntent, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)
            } catch (_: Exception) { emptyList() }
            availableTargets = resolved.mapNotNull { info ->
                val app = info.activityInfo ?: return@mapNotNull null
                if (app.packageName == packageName) return@mapNotNull null
                val appLabel = try { info.loadLabel(packageManager).toString() } catch (_: Exception) { app.packageName }
                CloneTarget(appLabel, app.packageName, app.name)
            }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.ROOT) }
            val names = if (availableTargets.isEmpty()) listOf("Tidak ada aplikasi yang mendukung tautan ini")
                else availableTargets.map { "${it.label}  ·  ${it.packageName}" }
            clonePicker.adapter = ArrayAdapter(this@FloatingService, android.R.layout.simple_spinner_dropdown_item, names)
            clonePicker.isEnabled = availableTargets.isNotEmpty()
        }
        platformPicker.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                loadCloneTargets(if (position == 0) "TikTok" else "Instagram")
                targetUrl.hint = if (position == 0) "Tautan profil / video TikTok" else "Tautan profil / postingan Instagram"
            }
        }
        loadCloneTargets("TikTok")
        box.addView(action("Muat ulang daftar clone") {
            loadCloneTargets(if (platformPicker.selectedItemPosition == 0) "TikTok" else "Instagram")
        })
        box.addView(action("BUKA DENGAN CLONE TERPILIH") {
            val raw = targetUrl.text.toString().trim()
            if (raw.isBlank()) {
                Toast.makeText(this@FloatingService, "Tempel tautan profil atau video terlebih dahulu", Toast.LENGTH_SHORT).show()
            } else if (availableTargets.isEmpty()) {
                Toast.makeText(this@FloatingService, "Tidak ditemukan aplikasi clone yang mendukung tautan ini. Aplikasi asli tidak akan dibuka otomatis.", Toast.LENGTH_LONG).show()
            } else {
                val normalized = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                val uri = try { android.net.Uri.parse(normalized) } catch (_: Exception) { null }
                val host = uri?.host?.lowercase(Locale.ROOT).orEmpty()
                val isTikTok = platformPicker.selectedItemPosition == 0
                val validHost = if (isTikTok) (host == "tiktok.com" || host.endsWith(".tiktok.com"))
                    else (host == "instagram.com" || host.endsWith(".instagram.com"))
                if (uri == null || !validHost) {
                    Toast.makeText(this@FloatingService, if (isTikTok) "Masukkan tautan TikTok yang valid" else "Masukkan tautan Instagram yang valid", Toast.LENGTH_LONG).show()
                } else {
                    val selected = availableTargets.getOrNull(clonePicker.selectedItemPosition)
                    if (selected == null) {
                        Toast.makeText(this@FloatingService, "Pilih aplikasi clone terlebih dahulu", Toast.LENGTH_SHORT).show()
                    } else try {
                        val explicitIntent = Intent(Intent.ACTION_VIEW, uri)
                            .setClassName(selected.packageName, selected.activityName)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        // Explicit component prevents Android from choosing the original TikTok/Instagram app.
                        startActivity(explicitIntent)
                    } catch (_: Exception) {
                        Toast.makeText(this@FloatingService, "Clone yang dipilih tidak dapat membuka tautan ini. Aplikasi asli tidak akan dibuka otomatis.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        })
        box.addView(label("CATATAN CEPAT",11f,0xFFB8A7F5.toInt()))
        val note=EditText(this).apply {
            setText(prefs.getString("note","")); hint="Tulis catatan…"; setTextColor(Color.WHITE); setHintTextColor(0xFF9993B7.toInt())
            textSize=13f; minLines=3; maxLines=5; inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            background=bg(0xAA0B0A1C.toInt(),14f); setPadding(10,8,10,8)
        }
        note.addTextChangedListener(object: android.text.TextWatcher {
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){prefs.edit().putString("note",s.toString()).apply()}
            override fun afterTextChanged(s:android.text.Editable?){}
        })
        box.addView(note)
        val actions=LinearLayout(this).apply { gravity=Gravity.CENTER }
        actions.addView(action("Salin catatan") { val cm=getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager; cm.setPrimaryClip(ClipData.newPlainText("Fasky",note.text)); Toast.makeText(this@FloatingService,"Tersalin",Toast.LENGTH_SHORT).show() })
        actions.addView(action("Tutup") { hidePanel() })
        box.addView(actions)
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(box) }
        val lp=params().apply { this.width=panelWidth; height=(resources.displayMetrics.heightPixels*0.78f).toInt(); x=12; y=(resources.displayMetrics.heightPixels*0.10f).toInt(); flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN }
        panel=scroll; wm.addView(scroll,lp)
    }
    private fun label(text:String,size:Float,color:Int)=TextView(this).apply { this.text=text; textSize=size; setTextColor(color); setPadding(4,7,4,7) }
    private fun action(text:String,click:()->Unit)=Button(this).apply { this.text=text; textSize=12f; isAllCaps=false; setTextColor(Color.WHITE); background=bg(0xFF39315F.toInt(),13f); setOnClickListener { click() } }
    private fun readLinks():JSONArray {
        val raw=prefs.getString("links",null)
        if(raw!=null) return try { JSONArray(raw) } catch (_:Exception) { JSONArray() }
        return JSONArray().apply {
            put(JSONObject().put("name","TikTok").put("url","https://www.tiktok.com"))
            put(JSONObject().put("name","Instagram").put("url","https://www.instagram.com"))
            put(JSONObject().put("name","Gmail").put("url","https://mail.google.com"))
            put(JSONObject().put("name","Drive").put("url","https://drive.google.com"))
            put(JSONObject().put("name","Forms").put("url","https://forms.google.com"))
            put(JSONObject().put("name","Spreadsheet").put("url","https://sheets.google.com"))
        }.also { prefs.edit().putString("links",it.toString()).apply() }
    }
    private fun openLink(url:String) {
        try { val uri=android.net.Uri.parse(if(url.startsWith("http")) url else "https://$url"); startActivity(Intent(Intent.ACTION_VIEW,uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_:Exception) { Toast.makeText(this,"Tidak dapat membuka tautan",Toast.LENGTH_SHORT).show() }
    }
    private fun addLink(done:()->Unit) {
        val layout=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(22,8,22,0) }
        val name=EditText(this).apply { hint="Nama pintasan" }
        val url=EditText(this).apply { hint="Alamat URL (https://...)"; inputType=InputType.TYPE_TEXT_VARIATION_URI }
        layout.addView(name); layout.addView(url)
        AlertDialog.Builder(this).setTitle("Tambah pintasan").setView(layout).setNegativeButton("Batal",null).setPositiveButton("Simpan") { _,_ ->
            if(name.text.isNotBlank() && url.text.isNotBlank()) { val arr=readLinks(); arr.put(JSONObject().put("name",name.text.toString()).put("url",url.text.toString())); prefs.edit().putString("links",arr.toString()).apply(); done() }
        }.show()
    }
    override fun onDestroy() { hidePanel(); try { bubble?.let { wm.removeView(it) } } catch (_:Exception){}; bubble=null; super.onDestroy() }
    override fun onBind(intent:Intent?):IBinder?=null
}
