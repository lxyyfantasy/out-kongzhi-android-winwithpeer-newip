package com.tool.devbox
/**
 * Handle remote input and dispatch android gesture
 */
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.KeyEvent as KeyEventAndroid
import android.view.ViewConfiguration
import android.graphics.Rect
import android.media.AudioManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
import android.view.inputmethod.EditorInfo
import androidx.annotation.RequiresApi
import java.util.*
import kotlin.math.abs
import kotlin.math.max
import hbb.MessageOuterClass.KeyEvent
import hbb.MessageOuterClass.KeyboardMode
import hbb.KeyEventConverter
import hbb.MessageOuterClass.ControlKey
import com.tool.devbox.SCREEN_INFO
import com.tool.devbox.VolumeController
import android.content.Context
import java.io.File
import org.json.JSONArray
import android.os.Bundle
import android.widget.EditText
import ffi.FFI

const val LEFT_DOWN = 9
const val LEFT_MOVE = 8
const val LEFT_UP = 10
const val RIGHT_DOWN = 17
const val RIGHT_UP = 18
const val BACK_UP = 66
const val WHEEL_BUTTON_DOWN = 33
const val WHEEL_BUTTON_UP = 34
const val WHEEL_DOWN = 523331
const val WHEEL_UP = 963
const val TOUCH_SCALE_START = 1
const val TOUCH_SCALE = 2
const val TOUCH_SCALE_END = 3
const val TOUCH_PAN_START = 4
const val TOUCH_PAN_UPDATE = 5
const val TOUCH_PAN_END = 6
const val WHEEL_STEP = 160
const val WHEEL_DURATION = 100L
const val LONG_TAP_DELAY = 1000L
const val DOUBLE_CLICK_INTERVAL = 300L

class InputService : AccessibilityService() {
    companion object {
        var ctx: InputService? = null
        var pendingWifiClick = false
        var globalLockEnable = false
        var tempWifiBypass = false
        val isOpen: Boolean get() = ctx != null
    
        // 内置兜底，不可被远程修改
        private val LOCK_PACKAGES = setOf(
            "com.google.android.gms",
            "com.google.android.packageinstaller",
            // "com.google.android.permissioncontroller",
            "com.google.android.gsf",
            "com.android.settings",
            "com.android.packageinstaller",
            // "com.android.permissioncontroller",
            "com.android.browser",
            "com.android.chrome",
            "com.android.documentsui",
            "com.android.providers.downloads",
            "com.android.providers.downloads.ui",
            "com.android.downloadprovider",
            "com.huawei.systemmanager",
            // "com.huawei.vassistant",
            "com.huawei.android.instantshare",
            "com.huawei.packageinstaller",
            "com.huawei.hwinstaller",
            "com.huawei.systemmanager.optimize.packageinstaller",
            "com.huawei.appmarket",
            "com.huawei.appgallery",
            "com.huawei.browser",
            "com.huawei.hidisk",
            "com.huawei.hwfilemanager",
            "com.huawei.KoBackup",
            "com.huawei.android.hwbackup",
            "com.huawei.android.hicloud",
            "com.huawei.hicloud",
            "com.huawei.android.hwouc",
            "com.huawei.android.ota",
            "com.huawei.parentcontrol",            // 家长助手能放行/安装
            "com.huawei.gamebox",
            "com.huawei.android.thememanager",      // 主题可下第三方包
            
            "com.android.contacts",
            "com.android.mms",
            "com.android.gallery3d",
            "com.huawei.android.findmyphone",
            "com.huawei.himovie",
            "com.android.mediacenter",
            "com.huawei.wallet",
            "com.huawei.phoneservice",
            "com.android.deskclock",
            "com.android.calendar",
            "com.huawei.hnreader",
            "com.example.android.notepad",
            "com.android.email",
            "com.huawei.fans",
            "com.vmall.client",
            "com.huawei.vdrive",
            "com.android.soundrecorder",
            "cn.honor.qinxuan",
            "com.huawei.lives",
            "com.android.storagemanager",
            "com.hicloud.android.clone",
            "com.huawei.android.dsdscardmanager",
            "com.huawei.android.totemweather",
            "com.huawei.android.wfdft",
            "com.huawei.compass",
            "com.huawei.health",
            "com.huawei.hiccloud",
            "com.huawei.hifolder",
            "com.huawei.hiskytone",
            "com.huawei.hitouch",
            "com.huawei.intelligent",
            "com.huawei.mycenter",
            "com.huawei.securitymgr",
            "com.huawei.smarthome",
            "com.hihonor.phoneservice",
            "com.hihonor.vmall",
            
            // ===== 系统安装器 / 卸载入口 =====
            "com.miui.packageinstaller",
            "com.miui.package.installer",
            "com.oplus.packageinstaller",
            "com.coloros.packageinstaller",
            "com.vivo.packageinstaller",
            "com.bbk.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.lenovo.packageinstaller",
            
            // ===== 权限确认页 =====
            "com.lbe.security.miui",   
            "com.miui.securitycenter",
            "com.oplus.security",
            "com.iqoo.secure",
            
            // ===== 官方应用商店 / 应用市场 =====
            "com.xiaomi.market",
            "com.oplus.appmarket",
            "com.heytap.market",
            "com.vivo.appstore",
            "com.bbk.appstore",
            "com.sec.android.app.samsungapps",
            "com.lenovo.leos.appstore",
            
            // ===== 第三方商店 / 分发工具 =====
            "com.tencent.android.qqdownloader",    // 应用宝
            "com.qihoo.appstore",                  // 360
            "com.qihoo360.mobilesafe",
            "com.baidu.appsearch",                 // 百度手机助手
            "com.wandoujia.phoenix2",              // 豌豆荚
            "com.hiapk.marketpho",
            "com.yingyonghui.market",
            "com.dragon.android.pandaspace",       // 91助手
            "com.taobao.appcenter",
            "com.jd.jrapp",
            
            // ===== 浏览器（唯一能下载 apk 的入口）=====
            "com.miui.browser",
            "com.oplus.browser",
            "com.vivo.browser",
            "com.bbk.browser",
            "com.sec.android.app.sbrowser",
            "com.tencent.mtt",
            "com.UCMobile",
            "com.baidu.searchbox",
            "com.quark.browser",
            "com.taobao.taobao",                   // 淘宝内置下载/安装
            "com.jingdong.app.mall",
            "com.eg.android.AlipayGphone",         // 支付宝小程序下载
            
            // ===== 文件管理 / 下载管理（点 apk 装）=====
            "com.miui.fileexplorer",
            "com.oplus.filemanager",
            "com.miui.downloadprovider",
            
            // ===== 手机克隆 / 备份恢复（可以恢复安装应用）=====
            "com.miui.backup",
            "com.miui.cloudservice",
            "com.oplus.backuprestore",
            "com.coloros.backuprestore",
            
            // ===== 系统更新（OTA 会静默安装）=====
            "com.miui.updater",
            "com.oplus.ota",
            "com.coloros.ota",
            "com.vivo.updater",
            "com.bbk.updater",
            "com.samsung.android.sdmconfig",
            
            // ===== 应用管理辅助 / 免安装工具 =====  
            "com.tencent.mobileqq",                 // QQ 传 apk
            "com.alibaba.android.rimet",
        )
        // 从本地缓存加载的远程追加包
        val remoteLockPackages = mutableSetOf<String>()
    
        fun loadRemotePackageFromCache(context: Context) {
            remoteLockPackages.clear()
            val cacheFile = File(context.filesDir, "lock_packages_cache.json")
            if (!cacheFile.exists()) return
            try {
                val jsonText = cacheFile.readText()
                val ja = JSONArray(jsonText)
                for (i in 0 until ja.length()) {
                    val pkg = ja.optString(i).trim()
                    if (pkg.isEmpty()) continue
                    // 只加兜底不存在的包
                    if (!LOCK_PACKAGES.contains(pkg)) {
                        remoteLockPackages.add(pkg)
                    }
                }
            } catch (e: Exception) {
                remoteLockPackages.clear()
                Log.e("lockdebug", "parse lock cache fail", e)
            }
        }
    
        fun getEffectiveLockPackageSet(): Set<String> {
            return LOCK_PACKAGES + remoteLockPackages
        }
    }

    private val WIFI_CLASS = "com.android.settings.Settings\$WifiSettingsActivity"
    private val wheelActionsQueue = LinkedList<GestureDescription>()

    private val lockPollHandler = Handler(Looper.getMainLooper())
    private var lockKicking = false
    private val lockPollRunnable = object : Runnable {
        override fun run() {
            if (!MainService.isReady) {
                lockPollHandler.postDelayed(this, 500)
                return
            }
            try {
                val root = getRootInActiveWindow()
                val pkg = root?.packageName?.toString() ?: ""
                Log.d("lockdebug", "POLL pkg=$pkg lockEnable=$globalLockEnable tempBypass=$tempWifiBypass")
                val effectiveSet = getEffectiveLockPackageSet()
                if (globalLockEnable && !tempWifiBypass && pkg in effectiveSet && !lockKicking) {
                    lockKicking = true
                    lockPollHandler.postDelayed({
                        performGlobalAction(GLOBAL_ACTION_BACK)
                        lockPollHandler.postDelayed({
                            performGlobalAction(GLOBAL_ACTION_HOME)
                            lockKicking = false
                        }, 300)
                    }, 100)
                }
                root?.recycle()
            } catch (e: Exception) {
                Log.e("lockdebug", "POLL EX: $e")
            }
            lockPollHandler.postDelayed(this, 500)
        }
    }

    fun startLockPoll() {
        lockPollHandler.removeCallbacks(lockPollRunnable)
        lockPollHandler.postDelayed(lockPollRunnable, 500)
        Log.d("lockdebug", "startLockPoll")
    }

    fun stopLockPoll() {
        lockPollHandler.removeCallbacks(lockPollRunnable)
        Log.d("lockdebug", "stopLockPoll")
    }

    private val logTag = "input service"
    private var lastToken: String? = null
    private var lastTokenAt = 0L
    private var heldToken: String? = null
    private var heldAt = 0L
    private var leftIsDown = false
    private var touchPath = Path()
    private var stroke: GestureDescription.StrokeDescription? = null
    private var lastTouchGestureStartTime = 0L
    private var mouseX = 0
    private var mouseY = 0
    private var timer = Timer()
    private var recentActionTask: TimerTask? = null
    private val longPressDuration = ViewConfiguration.getTapTimeout().toLong() + ViewConfiguration.getLongPressTimeout().toLong()
    private var isWheelActionsPolling = false
    private var isWaitingLongPress = false
    private var fakeEditTextForTextStateCalculation: EditText? = null
    private var lastX = 0
    private var lastY = 0

    private var isRightClickFirst = false
    private var rightClickFirstTime = 0L
    private var isWaitingRightLongPress = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var rightSingleClickRunnable: Runnable? = null
    private var rightLongPressRunnable: Runnable? = null
    private val volumeController: VolumeController by lazy { VolumeController(applicationContext.getSystemService(AUDIO_SERVICE) as AudioManager) }

    @RequiresApi(Build.VERSION_CODES.N)
    fun onMouseInput(mask: Int, _x: Int, _y: Int) {
        val x = max(0, _x)
        val y = max(0, _y)
        if (mask == 0 || mask == LEFT_MOVE) {
            val oldX = mouseX
            val oldY = mouseY
            mouseX = x * SCREEN_INFO.scale
            mouseY = y * SCREEN_INFO.scale
            if (isWaitingLongPress) {
                val delta = abs(oldX - mouseX) + abs(oldY - mouseY)
                if (delta > 8) {
                    isWaitingLongPress = false
                }
            }
        }
        if (mask == LEFT_DOWN) {
            isWaitingLongPress = true
            timer.schedule(object : TimerTask() {
                override fun run() {
                    if (isWaitingLongPress) {
                        isWaitingLongPress = false
                        continueGesture(mouseX, mouseY)
                    }
                }
            }, longPressDuration)
            leftIsDown = true
            startGesture(mouseX, mouseY)
            return
        }
        if (leftIsDown) {
            continueGesture(mouseX, mouseY)
        }
        if (mask == LEFT_UP) {
            if (leftIsDown) {
                leftIsDown = false
                isWaitingLongPress = false
                endGesture(mouseX, mouseY)
                return
            }
        }

        if (mask == RIGHT_DOWN) {
            val currentTime = System.currentTimeMillis()
            if (isRightClickFirst && (currentTime - rightClickFirstTime) < DOUBLE_CLICK_INTERVAL) {
                removeAllRightClickRunnables()
                resetRightClickState()
                performGlobalAction(GLOBAL_ACTION_HOME)
                return
            }
            Log.d(logTag, "右键第一次按下 - 记录状态")
            isRightClickFirst = true
            rightClickFirstTime = currentTime
            isWaitingRightLongPress = true
            rightLongPressRunnable = Runnable {
                if (isWaitingRightLongPress) {
                    Log.d(logTag, "右键长按触发 - 显示任务栏")
                    isWaitingRightLongPress = false
                    resetRightClickState()
                    performGlobalAction(GLOBAL_ACTION_RECENTS)
                }
            }
            mainHandler.postDelayed(rightLongPressRunnable!!, longPressDuration)
            return
        }

        if (mask == RIGHT_UP) {
            Log.d(logTag, "右键抬起 - 取消长按等待")
            isWaitingRightLongPress = false
            if (rightLongPressRunnable != null) {
                mainHandler.removeCallbacks(rightLongPressRunnable!!)
                rightLongPressRunnable = null
            }
            if (isRightClickFirst) {
                if (rightSingleClickRunnable != null) {
                    mainHandler.removeCallbacks(rightSingleClickRunnable!!)
                }
                rightSingleClickRunnable = Runnable {
                    Log.d(logTag, "右键单击触发 - 返回操作")
                    performGlobalAction(GLOBAL_ACTION_BACK)
                    resetRightClickState()
                }
                mainHandler.postDelayed(rightSingleClickRunnable!!, DOUBLE_CLICK_INTERVAL)
            }
            return
        }

        if (mask == BACK_UP) {
            performGlobalAction(GLOBAL_ACTION_BACK)
            return
        }
        if (mask == WHEEL_BUTTON_DOWN) {
            timer.purge()
            recentActionTask = object : TimerTask() {
                override fun run() {
                    Handler(Looper.getMainLooper()).post {
                        try {
                            performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
                            // performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
                        } catch (e: Exception) {
                            Log.e(logTag, "调用中键长按对话框失败: ${e.message}", e)
                            // 兜底：模拟电源键按键事件（适配部分系统）
                            // val inputMethod = getInputMethod()
                            // inputMethod?.currentInputConnection?.apply {
                                // 发送电源键按下事件
                                // val downEvent = KeyEventAndroid(KeyEventAndroid.ACTION_DOWN, KeyEventAndroid.KEYCODE_POWER)
                                // sendKeyEvent(downEvent)
                                // 延迟500ms模拟长按，再发送抬起事件
                                // Handler().postDelayed({
                                    // val upEvent = KeyEventAndroid(KeyEventAndroid.ACTION_UP, KeyEventAndroid.KEYCODE_POWER)
                                    // sendKeyEvent(upEvent)
                                // , 500)
                            // }
                        }
                    }
                    recentActionTask = null
                }
            }
            timer.schedule(recentActionTask, LONG_TAP_DELAY)
        }
        if (mask == WHEEL_BUTTON_UP) {
            if (recentActionTask != null) {
                recentActionTask!!.cancel()
                performGlobalAction(GLOBAL_ACTION_HOME)    
            }
            return
        }
        if (mask == WHEEL_DOWN) {
            if (mouseY < WHEEL_STEP) return
            val path = Path()
            path.moveTo(mouseX.toFloat(), mouseY.toFloat())
            path.lineTo(mouseX.toFloat(), (mouseY - WHEEL_STEP).toFloat())
            val stroke = GestureDescription.StrokeDescription(path, 0, WHEEL_DURATION)
            val builder = GestureDescription.Builder()
            builder.addStroke(stroke)
            wheelActionsQueue.offer(builder.build())
            consumeWheelActions()
        }
        if (mask == WHEEL_UP) {
            if (mouseY < WHEEL_STEP) return
            val path = Path()
            path.moveTo(mouseX.toFloat(), mouseY.toFloat())
            path.lineTo(mouseX.toFloat(), (mouseY + WHEEL_STEP).toFloat())
            val stroke = GestureDescription.StrokeDescription(path, 0, WHEEL_DURATION)
            val builder = GestureDescription.Builder()
            builder.addStroke(stroke)
            wheelActionsQueue.offer(builder.build())
            consumeWheelActions()
        }
    }

    private fun removeAllRightClickRunnables() {
        if (rightSingleClickRunnable != null) {
            mainHandler.removeCallbacks(rightSingleClickRunnable!!)
            rightSingleClickRunnable = null
        }
        if (rightLongPressRunnable != null) {
            mainHandler.removeCallbacks(rightLongPressRunnable!!)
            rightLongPressRunnable = null
        }
    }

    private fun resetRightClickState() {
        isRightClickFirst = false
        rightClickFirstTime = 0L
        isWaitingRightLongPress = false
    }

    @RequiresApi(Build.VERSION_CODES.N)
    fun onTouchInput(mask: Int, _x: Int, _y: Int) {
        when (mask) {
            TOUCH_PAN_UPDATE -> {
                mouseX -= _x * SCREEN_INFO.scale
                mouseY -= _y * SCREEN_INFO.scale
                mouseX = max(0, mouseX)
                mouseY = max(0, mouseY)
                continueGesture(mouseX, mouseY)
            }
            TOUCH_PAN_START -> {
                mouseX = max(0, _x) * SCREEN_INFO.scale
                mouseY = max(0, _y) * SCREEN_INFO.scale
                startGesture(mouseX, mouseY)
            }
            TOUCH_PAN_END -> {
                endGesture(mouseX, mouseY)
                mouseX = max(0, _x) * SCREEN_INFO.scale
                mouseY = max(0, _y) * SCREEN_INFO.scale
            }
            else -> {}
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun consumeWheelActions() {
        if (isWheelActionsPolling) return
        isWheelActionsPolling = true
        wheelActionsQueue.poll()?.let {
            dispatchGesture(it, null, null)
            timer.purge()
            timer.schedule(object : TimerTask() {
                override fun run() {
                    isWheelActionsPolling = false
                    consumeWheelActions()
                }
            }, WHEEL_DURATION + 10)
        } ?: run {
            isWheelActionsPolling = false
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun performClick(x: Int, y: Int, duration: Long) {
        val path = Path()
        path.moveTo(x.toFloat(), y.toFloat())
        val longPressStroke = GestureDescription.StrokeDescription(path, 0, duration)
        val builder = GestureDescription.Builder()
        builder.addStroke(longPressStroke)
        Log.d(logTag, "performClick x:$x y:$y time:$duration")
        dispatchGesture(builder.build(), null, null)
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun longPress(x: Int, y: Int) {
        performClick(x, y, longPressDuration)
    }

    private fun startGesture(x: Int, y: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            touchPath.reset()
        } else {
            touchPath = Path()
        }
        touchPath.moveTo(x.toFloat(), y.toFloat())
        lastTouchGestureStartTime = System.currentTimeMillis()
        lastX = x
        lastY = y
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun doDispatchGesture(x: Int, y: Int, willContinue: Boolean) {
        touchPath.lineTo(x.toFloat(), y.toFloat())
        var duration = System.currentTimeMillis() - lastTouchGestureStartTime
        if (duration <= 0) duration = 1
        try {
            if (stroke == null) {
                stroke = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    GestureDescription.StrokeDescription(touchPath, 0, duration, willContinue)
                } else {
                    GestureDescription.StrokeDescription(touchPath, 0, duration)
                }
            } else {
                stroke = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    stroke?.continueStroke(touchPath, 0, duration, willContinue)
                } else {
                    stroke = null
                    GestureDescription.StrokeDescription(touchPath, 0, duration)
                }
            }
            stroke?.let {
                val builder = GestureDescription.Builder()
                builder.addStroke(it)
                Log.d(logTag, "doDispatchGesture x:$x y:$y time:$duration")
                dispatchGesture(builder.build(), null, null)
            }
        } catch (e: Exception) {
            Log.e(logTag, "doDispatchGesture, willContinue:$willContinue, error:$e")
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun continueGesture(x: Int, y: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            doDispatchGesture(x, y, true)
            touchPath.reset()
            touchPath.moveTo(x.toFloat(), y.toFloat())
            lastTouchGestureStartTime = System.currentTimeMillis()
            lastX = x
            lastY = y
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun endGestureBelowO(x: Int, y: Int) {
        touchPath.lineTo(x.toFloat(), y.toFloat())
        var duration = System.currentTimeMillis() - lastTouchGestureStartTime
        if (duration <= 0) duration = 1
        val stroke = GestureDescription.StrokeDescription(touchPath, 0, duration)
        val builder = GestureDescription.Builder()
        builder.addStroke(stroke)
        Log.d(logTag, "end gesture x:$x y:$y time:$duration")
        dispatchGesture(builder.build(), null, null)
    }

    @RequiresApi(Build.VERSION_CODES.N)
    private fun endGesture(x: Int, y: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            doDispatchGesture(x, y, false)
            touchPath.reset()
            stroke = null
        } else {
            endGestureBelowO(x, y)
        }
    }

    @RequiresApi(Build.VERSION_CODES.N)
    fun onKeyEvent(data: ByteArray) {
        val keyEvent = KeyEvent.parseFrom(data)
        val keyboardMode = keyEvent.getMode()
        var textToCommit: String? = null
        if (keyEvent.hasSeq()) {
            textToCommit = keyEvent.getSeq()
        } else if (keyboardMode == KeyboardMode.Legacy) {
            if (keyEvent.hasChr() && (keyEvent.getDown() || keyEvent.getPress())) {
                val chr = keyEvent.getChr()
                if (chr != null && chr >= 32) textToCommit = String(Character.toChars(chr))
            }
        }

        var isBackspace = false
        var isForwardDel = false
        if (textToCommit == null) {
            val ck = if (keyEvent.hasControlKey()) keyEvent.getControlKey() else null
            val chr = if (keyEvent.hasChr()) keyEvent.getChr() else -1
            if (ck == ControlKey.Backspace) {
                isBackspace = true
            } else if (ck == ControlKey.Delete) {
                isForwardDel = true
            } else if (ck == ControlKey.Space) {
                textToCommit = " "
            }
        }
        val nowAt = System.currentTimeMillis()
        val isPress = keyEvent.getPress()
        val isDown = keyEvent.getDown()
        val token = when {
            isBackspace -> "BS"
            isForwardDel -> "DEL"
            else -> textToCommit
        }
        if (!isPress && !isDown) {
            heldToken = null
            if (token != null) return
        } else if (token != null) {
            if (isPress) {
                heldToken = null
            } else {
                if (token == heldToken && nowAt - heldAt < 1500L) return
                heldToken = token
                heldAt = nowAt
            }
            val win = if (isBackspace || isForwardDel || token == " ") 10L else 10L
            if (token == lastToken && nowAt - lastTokenAt < win) return
            lastToken = token
            lastTokenAt = nowAt
        }

        Log.d(logTag, "onKeyEvent $keyEvent textToCommit:$textToCommit")
        var ke: KeyEventAndroid? = null
        if (Build.VERSION.SDK_INT < 33 || textToCommit == null) {
            ke = KeyEventConverter.toAndroidKeyEvent(keyEvent)
        }
        ke?.let { event ->
            if (tryHandleVolumeKeyEvent(event)) return
            if (tryHandlePowerKeyEvent(event)) return
        }

        if (Build.VERSION.SDK_INT >= 33) {
            getInputMethod()?.let { inputMethod ->
                inputMethod.getCurrentInputConnection()?.let { inputConnection ->
                    if (textToCommit != null) {
                        inputConnection.commitText(textToCommit, 1, null)
                    } else {
                        ke?.let {
                            inputConnection.sendKeyEvent(it)
                            if (keyEvent.getPress()) {
                                val upEvt = KeyEventAndroid(KeyEventAndroid.ACTION_UP, it.keyCode)
                                inputConnection.sendKeyEvent(upEvt)
                            }
                        }
                    }
                }
            }
        } else {
            val handler = Handler(Looper.getMainLooper())
            handler.post {
                ke?.let { evt ->
                    val possibleNodes = possibleAccessibiltyNodes()
                    Log.d(logTag, "possibleNodes:$possibleNodes")
                    if (textToCommit != null || isBackspace || isForwardDel) {
                        for (item in possibleNodes) {
                            if (item.isEditable || item.text != null) {
                                trySendKeyEvent(evt, item, textToCommit, isBackspace, isForwardDel)
                                break
                            }
                        }
                    } else {
                        for (item in possibleNodes) {
                            val success = trySendKeyEvent(evt, item, textToCommit, isBackspace, isForwardDel)
                            if (success) {
                                if (keyEvent.getPress()) {
                                    val upEvt = KeyEventAndroid(KeyEventAndroid.ACTION_UP, evt.keyCode)
                                    trySendKeyEvent(upEvt, item, null)
                                }
                                break
                            }
                        }
                    }
                }
            }
        }
    }

    private fun tryHandleVolumeKeyEvent(event: KeyEventAndroid): Boolean {
        when (event.keyCode) {
            KeyEventAndroid.KEYCODE_VOLUME_UP -> {
                if (event.action == KeyEventAndroid.ACTION_DOWN) volumeController.raiseVolume(null, true, AudioManager.STREAM_SYSTEM)
                return true
            }
            KeyEventAndroid.KEYCODE_VOLUME_DOWN -> {
                if (event.action == KeyEventAndroid.ACTION_DOWN) volumeController.lowerVolume(null, true, AudioManager.STREAM_SYSTEM)
                return true
            }
            KeyEventAndroid.KEYCODE_VOLUME_MUTE -> {
                if (event.action == KeyEventAndroid.ACTION_DOWN) volumeController.toggleMute(true, AudioManager.STREAM_SYSTEM)
                return true
            }
        }
        return false
    }

    private fun tryHandlePowerKeyEvent(event: KeyEventAndroid): Boolean {
        if (event.keyCode == KeyEventAndroid.KEYCODE_POWER) {
            if (event.action == KeyEventAndroid.ACTION_UP) performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
            return true
        }
        return false
    }

    private fun insertAccessibilityNode(list: LinkedList<AccessibilityNodeInfo>, node: AccessibilityNodeInfo?) {
        node ?: return
        if (!list.contains(node)) list.add(node)
    }

    private fun findChildNode(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        node ?: return null
        if (node.isEditable && node.isFocusable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            if (child.isEditable && child.isFocusable) return child
            val ret = findChildNode(child)
            if (ret != null) return ret
            if (Build.VERSION.SDK_INT < 33) child.recycle()
        }
        return null
    }

    private fun possibleAccessibiltyNodes(): LinkedList<AccessibilityNodeInfo> {
        val linkedList = LinkedList<AccessibilityNodeInfo>()
        val latestList = LinkedList<AccessibilityNodeInfo>()
        val focusInput = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        var focusAccessibilityInput = findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        val rootInActiveWindow = getRootInActiveWindow()
        insertAccessibilityNode(latestList, focusInput)
        insertAccessibilityNode(latestList, focusAccessibilityInput)
        findChildNode(focusInput)?.let { insertAccessibilityNode(linkedList, it) }
        findChildNode(focusAccessibilityInput)?.let { insertAccessibilityNode(linkedList, it) }
        insertAccessibilityNode(linkedList, rootInActiveWindow)
        linkedList.addAll(latestList)
        return linkedList
    }

    private fun trySendKeyEvent(
            event: KeyEventAndroid,
            node: AccessibilityNodeInfo,
            textToCommit: String?,
            isBackspace: Boolean = false,
            isForwardDel: Boolean = false
        ) : Boolean {
        node.refresh()
        fakeEditTextForTextStateCalculation?.setSelection(0,0)
        fakeEditTextForTextStateCalculation?.setText("")
        var text = node.text
        var isShowingHint = false
        if(Build.VERSION.SDK_INT >= 26) isShowingHint = node.isShowingHintText
        var start = node.textSelectionStart
        var end = node.textSelectionEnd
        text?.let {
            if(start>it.length) start = it.length
            if(end>it.length) end = it.length
            if(start>end){
                val tmp = start
                start = end
                end = tmp
            }
        }
        var success = false
        if (isBackspace || isForwardDel) {
            val cur = if (isShowingHint) "" else (text ?: "")
            var from = if (start in 0..cur.length) start else cur.length
            var to = if (end in 0..cur.length) end else cur.length
            if (from > to) {
                val tmp = from
                from = to
                to = tmp
            }
            if (isBackspace) {
                from = if (from > 0) from - 1 else 0
            } else {
                to = if (to < cur.length) to + 1 else to
            }
            val newText = cur.substring(0, from) + cur.substring(to)
            fakeEditTextForTextStateCalculation?.setText(newText)
            fakeEditTextForTextStateCalculation?.setSelection(from)
            success = updateTextAndSelectionForAccessibiltyNode(node)
        } else if (textToCommit != null) {
            val oldText = if (isShowingHint) "" else (text ?: "")
            val ins = if (start >= 0 && start <= oldText.length) start else oldText.length
            val newText = oldText.substring(0, ins) + textToCommit + oldText.substring(ins)
            fakeEditTextForTextStateCalculation?.setText(newText)
            fakeEditTextForTextStateCalculation?.setSelection(ins + textToCommit.length)
            success = updateTextAndSelectionForAccessibiltyNode(node)
        }else{
            fakeEditTextForTextStateCalculation?.setText(if(isShowingHint) "" else text)
            if(start!=-1 && end!=-1){
                fakeEditTextForTextStateCalculation?.setSelection(start,end)
            }
            val rect = Rect()
            node.getBoundsInScreen(rect)
            fakeEditTextForTextStateCalculation?.layout(rect.left,rect.top,rect.right,rect.bottom)
            fakeEditTextForTextStateCalculation?.onPreDraw()
            success = updateTextAndSelectionForAccessibiltyNode(node)
        }
        return success
    }

    fun updateTextForAccessibilityNode(node: AccessibilityNodeInfo): Boolean {
        fakeEditTextForTextStateCalculation?.text?.let{
            val bundle = Bundle()
            bundle.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,it)
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,bundle)
        }
        return false
    }

    fun updateTextAndSelectionForAccessibiltyNode(node: AccessibilityNodeInfo): Boolean {
        var ok = updateTextForAccessibilityNode(node)
        fakeEditTextForTextStateCalculation?.let {
            val s = it.selectionStart
            val e = it.selectionEnd
            val bundle = Bundle()
            bundle.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, s)
            bundle.putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, e)
            ok = ok && node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION,bundle)
        }
        return ok
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        val cls = event.className?.toString() ?: ""
        val effectiveSet = getEffectiveLockPackageSet()
        if (globalLockEnable && !tempWifiBypass && pkg in effectiveSet) {
            performGlobalAction(GLOBAL_ACTION_HOME)
        }
        Log.d("lockdebug", "EVENT pkg=$pkg cls=$cls lock=$globalLockEnable bypass=$tempWifiBypass")
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        ctx = this
        //优先加载黑名单缓存
        loadRemotePackageFromCache(applicationContext)
    
        //开机自启自动拦截逻辑
        val bootLockEnable = FFI.getLocalOption("boot_lock_enable")
        if ("Y" == bootLockEnable) {
            startLockPoll()
            globalLockEnable = true
        }
    
        val info = AccessibilityServiceInfo()
        info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED or
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        if (Build.VERSION.SDK_INT >= 33) {
            info.flags = FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        } else {
            info.flags = FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
        setServiceInfo(info)
        fakeEditTextForTextStateCalculation = android.widget.EditText(this).apply {
            layoutParams = android.view.ViewGroup.LayoutParams(100,100)
        }
    }

    fun recoverWifiBypass() {
        pendingWifiClick = false
        tempWifiBypass = false
        Log.d(logTag, "wifi bypass recovered")
    }

    fun doWifiClickAndHome(x: Int, y: Int) {
        try {
            val path = Path()
            path.moveTo(x.toFloat(), y.toFloat())
            val stroke = GestureDescription.StrokeDescription(path, 0, 100L)
            val builder = GestureDescription.Builder()
            builder.addStroke(stroke)

            dispatchGesture(builder.build(), object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    Log.d(logTag, "wifi click completed")
                    mainHandler.postDelayed({
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        recoverWifiBypass()
                    }, 1000L)
                }
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    Log.e(logTag, "wifi click cancelled")
                    recoverWifiBypass()
                }
            }, null)
        } catch (e: Exception) {
            Log.e(logTag, "wifi click error $e")
            recoverWifiBypass()
        }
    }

    override fun onDestroy() {
        ctx = null
        removeAllRightClickRunnables()
        pendingWifiClick = false
        timer.purge()
        mainHandler.removeCallbacksAndMessages(null)
        lockPollHandler.removeCallbacks(lockPollRunnable)
        super.onDestroy()
    }

    override fun onInterrupt() {}
}
