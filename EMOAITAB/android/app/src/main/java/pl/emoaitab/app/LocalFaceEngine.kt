package pl.emoaitab.app

import android.content.Context
import android.graphics.Bitmap
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.io.File
import java.nio.FloatBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Local YuNet detection and SFace embeddings. Only vectors leave this class; frames are not retained. */
class LocalFaceEngine(context: Context) : AutoCloseable {
    private val environment = OrtEnvironment.getEnvironment()
    private val yunet: OrtSession
    private val sface: OrtSession
    private var closed = false

    init {
        val directory = File(context.noBackupFilesDir, "face-models").apply { mkdirs() }
        fun session(name: String): OrtSession = OrtSession.SessionOptions().use { options ->
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            options.addConfigEntry("session.intra_op.allow_spinning", "0")
            options.addConfigEntry("session.inter_op.allow_spinning", "0")
            environment.createSession(copyAsset(context, name, directory).absolutePath, options)
        }
        yunet = session("face_detection_yunet_2023mar.onnx")
        sface = try { session("face_recognition_sface_2021dec.onnx") } catch (error: Exception) { yunet.close(); throw error }
    }

    @Synchronized fun detect(frame: Bitmap, threshold: Float = 0.82f): List<Face> {
        check(!closed) { "Face engine closed" }
        val input = FloatArray(3 * INPUT_SIDE * INPUT_SIDE)
        // Keep the full tablet-camera frame geometry. YuNet has a fixed 640-square
        // tensor; we scale proportionally and pad the bottom/right as its reference does.
        val scale = min(INPUT_SIDE.toFloat() / frame.width, INPUT_SIDE.toFloat() / frame.height)
        val contentWidth = (frame.width * scale).toInt().coerceIn(1, INPUT_SIDE)
        val contentHeight = (frame.height * scale).toInt().coerceIn(1, INPUT_SIDE)
        val pixels = IntArray(frame.width * frame.height)
        frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
        for (y in 0 until contentHeight) {
            val sourceY = min(frame.height - 1, (y / scale).toInt())
            for (x in 0 until contentWidth) {
                val sourceX = min(frame.width - 1, (x / scale).toInt())
                val color = pixels[sourceY * frame.width + sourceX]
                val offset = y * INPUT_SIDE + x
                input[offset] = (color and 0xff).toFloat() // YuNet expects BGR
                input[INPUT_SIDE * INPUT_SIDE + offset] = ((color shr 8) and 0xff).toFloat()
                input[2 * INPUT_SIDE * INPUT_SIDE + offset] = ((color shr 16) and 0xff).toFloat()
            }
        }
        val tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(input), longArrayOf(1, 3, INPUT_SIDE.toLong(), INPUT_SIDE.toLong()))
        val outputs = tensor.use { yunet.run(mapOf(yunet.inputNames.first() to it)) }
        outputs.use { result ->
            val candidates = mutableListOf<Face>()
            for (stride in STRIDES) {
                val cls = floats(result["cls_$stride"].get() as OnnxTensor)
                val obj = floats(result["obj_$stride"].get() as OnnxTensor)
                val boxes = floats(result["bbox_$stride"].get() as OnnxTensor)
                val landmarks = floats(result["kps_$stride"].get() as OnnxTensor)
                val columns = INPUT_SIDE / stride
                val rows = INPUT_SIDE / stride
                for (index in 0 until columns * rows) {
                    val score = sqrt((cls[index].coerceIn(0f, 1f) * obj[index].coerceIn(0f, 1f)).toDouble()).toFloat()
                    if (score < threshold) continue
                    val row = index / columns
                    val column = index % columns
                    val centerX = (column + boxes[index * 4]) * stride
                    val centerY = (row + boxes[index * 4 + 1]) * stride
                    val width = exp(boxes[index * 4 + 2].toDouble()).toFloat() * stride
                    val height = exp(boxes[index * 4 + 3].toDouble()).toFloat() * stride
                    val points = Array(5) { p ->
                        floatArrayOf(
                            (landmarks[index * 10 + p * 2] + column) * stride / scale,
                            (landmarks[index * 10 + p * 2 + 1] + row) * stride / scale
                        )
                    }
                    candidates += Face(
                        ((centerX - width / 2) / scale).coerceIn(0f, frame.width.toFloat()),
                        ((centerY - height / 2) / scale).coerceIn(0f, frame.height.toFloat()),
                        (width / scale).coerceAtMost(frame.width.toFloat()),
                        (height / scale).coerceAtMost(frame.height.toFloat()), points, score
                    )
                }
            }
            return suppress(candidates)
        }
    }

    @Synchronized fun embedding(frame: Bitmap, face: Face): FloatArray {
        check(!closed) { "Face engine closed" }
        val aligned = align(frame, face.landmarks)
        val pixels = IntArray(aligned.width * aligned.height)
        aligned.getPixels(pixels, 0, aligned.width, 0, 0, aligned.width, aligned.height)
        val plane = aligned.width * aligned.height
        val input = FloatArray(3 * plane)
        for (i in pixels.indices) {
            val color = pixels[i]
            input[i] = ((color shr 16) and 0xff).toFloat() // SFace feature() swaps BGR to RGB
            input[plane + i] = ((color shr 8) and 0xff).toFloat()
            input[2 * plane + i] = (color and 0xff).toFloat()
        }
        aligned.recycle()
        val tensor = OnnxTensor.createTensor(environment, FloatBuffer.wrap(input), longArrayOf(1, 3, 112, 112))
        val result = tensor.use { sface.run(mapOf(sface.inputNames.first() to it)) }
        val values = result.use { floats(it[sface.outputNames.first()].get() as OnnxTensor) }
        val norm = sqrt(values.sumOf { it.toDouble() * it.toDouble() }).toFloat().coerceAtLeast(1e-8f)
        return FloatArray(values.size) { values[it] / norm }
    }

    @Synchronized override fun close() {
        if (closed) return
        closed = true
        yunet.close()
        sface.close()
    }

    data class Face(val x: Float, val y: Float, val width: Float, val height: Float, val landmarks: Array<FloatArray>, val confidence: Float)

    companion object {
        private const val INPUT_SIDE = 640
        private val STRIDES = intArrayOf(8, 16, 32)
        private val TEMPLATE = arrayOf(
            floatArrayOf(38.2946f, 51.6963f), floatArrayOf(73.5318f, 51.5014f),
            floatArrayOf(56.0252f, 71.7366f), floatArrayOf(41.5493f, 92.3655f), floatArrayOf(70.7299f, 92.2041f)
        )

        private fun copyAsset(context: Context, name: String, directory: File): File {
            val target = File(directory, name)
            if (!target.exists() || target.length() == 0L) context.assets.open(name).use { input -> target.outputStream().use(input::copyTo) }
            return target
        }

        private fun floats(tensor: OnnxTensor): FloatArray {
            val buffer = tensor.floatBuffer
            return FloatArray(buffer.remaining()).also { buffer.get(it) }
        }

        private fun align(source: Bitmap, landmarks: Array<FloatArray>): Bitmap {
            val srcX = landmarks.map { it[0] }.average().toFloat()
            val srcY = landmarks.map { it[1] }.average().toFloat()
            val dstX = TEMPLATE.map { it[0] }.average().toFloat()
            val dstY = TEMPLATE.map { it[1] }.average().toFloat()
            var dot = 0.0
            var cross = 0.0
            var variance = 0.0
            for (i in 0 until 5) {
                val x = landmarks[i][0] - srcX
                val y = landmarks[i][1] - srcY
                val u = TEMPLATE[i][0] - dstX
                val v = TEMPLATE[i][1] - dstY
                dot += x * u + y * v
                cross += x * v - y * u
                variance += x * x + y * y
            }
            val a = (dot / variance).toFloat()
            val b = (cross / variance).toFloat()
            val denominator = a * a + b * b
            val tx = dstX - a * srcX + b * srcY
            val ty = dstY - b * srcX - a * srcY
            val pixels = IntArray(112 * 112)
            for (y in 0 until 112) for (x in 0 until 112) {
                val dx = x - tx
                val dy = y - ty
                val sx = (a * dx + b * dy) / denominator
                val sy = (-b * dx + a * dy) / denominator
                val ix = sx.toInt().coerceIn(0, source.width - 1)
                val iy = sy.toInt().coerceIn(0, source.height - 1)
                pixels[y * 112 + x] = source.getPixel(ix, iy)
            }
            return Bitmap.createBitmap(pixels, 112, 112, Bitmap.Config.ARGB_8888)
        }

        private fun suppress(faces: List<Face>): List<Face> {
            val candidates = faces.sortedByDescending { it.confidence }.toMutableList()
            val kept = mutableListOf<Face>()
            while (candidates.isNotEmpty() && kept.size < 12) {
                val best = candidates.removeAt(0)
                kept += best
                candidates.removeAll { iou(best, it) > 0.30f }
            }
            return kept
        }

        private fun iou(a: Face, b: Face): Float {
            val left = max(a.x, b.x)
            val top = max(a.y, b.y)
            val right = min(a.x + a.width, b.x + b.width)
            val bottom = min(a.y + a.height, b.y + b.height)
            val overlap = max(0f, right - left) * max(0f, bottom - top)
            val union = a.width * a.height + b.width * b.height - overlap
            return if (union > 0f) overlap / union else 0f
        }
    }
}
