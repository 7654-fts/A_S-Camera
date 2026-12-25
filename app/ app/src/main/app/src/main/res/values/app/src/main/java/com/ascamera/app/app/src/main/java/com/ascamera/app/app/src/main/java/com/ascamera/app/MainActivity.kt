
package com.ascamera.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var previewView: PreviewView
    private lateinit var captureButton: Button
    private lateinit var status: TextView

    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private var camera: Camera? = null
    private var isRecording = false
    private var flashOn = false

    private val permissions = arrayOf(
        Manifest.permission.CAMERA,
        Manifest.permission.RECORD_AUDIO
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createInterface()

        if (hasPermissions()) {
            startCamera()
        } else {
            requestPermissions(permissions, 100)
        }
    }

    private fun hasPermissions(): Boolean {
        return permissions.all {
            ContextCompat.checkSelfPermission(
                this, it
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(
            requestCode, permissions, grantResults
        )

        if (requestCode == 100 && hasPermissions()) {
            startCamera()
        } else if (requestCode == 100) {
            Toast.makeText(
                this,
                "يجب السماح باستخدام الكاميرا",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun createInterface() {

        val main = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        val header = TextView(this).apply {
            text = "A_S CAMERA"
            textSize = 23f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
            setPadding(10, 20, 10, 20)
        }

        main.addView(header)

        previewView = PreviewView(this).apply {
            implementationMode =
                PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        main.addView(
            previewView,
            LinearLayout.LayoutParams(
                -1, 0, 1f
            )
        )

        status = TextView(this).apply {
            text = "READY"
            gravity = Gravity.CENTER
            textSize = 12f
            setTextColor(Color.LTGRAY)
            setPadding(5, 10, 5, 10)
        }

        main.addView(status)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(10, 10, 10, 20)
        }

        val row = LinearLayout(this).apply {
            gravity = Gravity.CENTER
        }

        row.addView(makeButton("FLASH") {
            flashOn = !flashOn
            imageCapture?.flashMode =
                if (flashOn) ImageCapture.FLASH_MODE_ON
                else ImageCapture.FLASH_MODE_OFF
            toast(if (flashOn) "FLASH ON" else "FLASH OFF")
        })

        row.addView(makeButton("PHOTO") {
            takePhoto()
        })

        row.addView(makeButton("SWITCH") {
            switchCamera()
        })

        controls.addView(row)

        captureButton = makeButton("START VIDEO") {
            toggleVideo()
        }

        controls.addView(captureButton)

        main.addView(controls)

        setContentView(main)
    }

    private fun makeButton(
        title: String,
        action: () -> Unit
    ): Button {
        return Button(this).apply {
            text = title
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(65, 70, 76))
            setOnClickListener { action() }

            val params = LinearLayout.LayoutParams(
                0, 55, 1f
            )
            params.setMargins(4, 5, 4, 5)
            layoutParams = params
        }
    }

    private var lensFacing =
        CameraSelector.LENS_FACING_BACK

    private fun startCamera() {

        val future =
            ProcessCameraProvider.getInstance(this)

        future.addListener({

            val provider = future.get()

            val preview = Preview.Builder().build()

            preview.setSurfaceProvider(
                previewView.surfaceProvider
            )

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(
                    ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                )
                .build()

            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.fromOrderedList(
                        listOf(
                            Quality.UHD,
                            Quality.FHD,
                            Quality.HD,
                            Quality.SD
                        ),
                        FallbackStrategy.lowerQualityOrHigherThan(
                            Quality.SD
                        )
                    )
                )
                .build()

            videoCapture = VideoCapture.withOutput(recorder)

            try {
                provider.unbindAll()

                val selector =
                    CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                camera = provider.bindToLifecycle(
                    this,
                    selector,
                    preview,
                    imageCapture,
                    videoCapture
                )

                status.text = "A_S CAMERA • READY"

            } catch (e: Exception) {
                toast("تعذر تشغيل الكاميرا")
            }

        }, ContextCompat.getMainExecutor(this))
    }

    private fun takePhoto() {

        val capture = imageCapture ?: return

        val directory =
            getExternalFilesDir("Pictures") ?: filesDir

        val file = File(
            directory,
            "AS_${timestamp()}.jpg"
        )

        val options =
            ImageCapture.OutputFileOptions.Builder(file)
                .build()

        capture.takePicture(
            options,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {

                override fun onImageSaved(
                    result: ImageCapture.OutputFileResults
                ) {
                    toast("تم التقاط الصورة بنجاح")
                }

                override fun onError(
                    exception: ImageCaptureException
                ) {
                    toast("فشل التقاط الصورة")
                }
            }
        )
    }

    private fun toggleVideo() {

        if (isRecording) {
            recording?.stop()
            return
        }

        val capture = videoCapture ?: return

        val directory =
            getExternalFilesDir("Movies") ?: filesDir

        val file = File(
            directory,
            "AS_${timestamp()}.mp4"
        )

        val output =
            FileOutputOptions.Builder(file).build()

        var pending =
            capture.output.prepareRecording(this, output)

        if (
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            pending = pending.withAudioEnabled()
        }

        recording = pending.start(
            ContextCompat.getMainExecutor(this)
        ) { event ->

            when (event) {

                is VideoRecordEvent.Start -> {
                    isRecording = true
                    captureButton.text = "STOP VIDEO"
                    status.text = "● RECORDING"
                }

                is VideoRecordEvent.Finalize -> {
                    isRecording = false
                    recording = null
                    captureButton.text = "START VIDEO"
                    status.text = "A_S CAMERA • READY"

                    if (!event.hasError()) {
                        toast("تم حفظ الفيديو")
                    } else {
                        toast("حدث خطأ أثناء التسجيل")
                    }
                }
            }
        }
    }

    private fun switchCamera() {

        if (isRecording) {
            toast("أوقف التسجيل أولاً")
            return
        }

        lensFacing =
            if (lensFacing ==
                CameraSelector.LENS_FACING_BACK
            ) {
                CameraSelector.LENS_FACING_FRONT
            } else {
                CameraSelector.LENS_FACING_BACK
            }

        startCamera()
    }

    private fun timestamp(): String {
        return SimpleDateFormat(
            "yyyyMMdd_HHmmss",
            Locale.US
        ).format(Date())
    }

    private fun toast(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}
