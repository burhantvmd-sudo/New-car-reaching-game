package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Single material-grouped sub-mesh for an imported 3D car.
 * When [textureBitmap] and [uvBuffer] are non-null, it is rendered with TexturedCarShaderProgram
 * so paint colors, stripes, decals, lights, and wheels match the original .GLB file faithfully.
 */
data class CarMeshPart(
    val mesh: MeshData,
    val uvBuffer: FloatBuffer? = null,
    val textureBitmap: Bitmap? = null,
    val textureKey: Int = -1
)

/**
 * Runtime cache and persistent storage for user-imported .GLB (glTF 2.0 binary)
 * and .OBJ 3D car models. Loaded models are normalized (centered, grounded on Y=0,
 * auto-oriented along +Z, scaled to racing proportions) and immediately exposed
 * to both the 3D Garage turntable and Race engine.
 */
data class LoadedCustomCar(
    val fileName: String,
    val meshData: MeshData,
    val triangleCount: Int,
    val version: Long,
    val includesWheels: Boolean = true,
    val lengthMeters: Float = 4.95f,
    val parts: List<CarMeshPart> = emptyList()
)

object CustomCarStore {
    private const val TAG = "CustomCarStore"
    private const val CUSTOM_DIR = "custom_cars"
    private const val SAVED_GLB_FILE = "custom_car.glb"
    private const val SAVED_META_FILE = "custom_car.txt"

    private val _state = MutableStateFlow<LoadedCustomCar?>(null)
    val state: StateFlow<LoadedCustomCar?> = _state.asStateFlow()

    @Volatile
    var current: LoadedCustomCar? = null
        private set

    fun restoreSavedIfPresent(context: Context) {
        if (current != null) return
        val dir = File(context.applicationContext.filesDir, CUSTOM_DIR)
        val glbFile = File(dir, SAVED_GLB_FILE)
        if (!glbFile.exists() || glbFile.length() < 20L) return
        val metaFile = File(dir, SAVED_META_FILE)
        val displayName = if (metaFile.exists()) {
            metaFile.readText().trim().ifBlank { "Custom GLB Car" }
        } else {
            "Custom GLB Car"
        }
        runCatching {
            val bytes = glbFile.readBytes()
            val parsed = GlbModelLoader.parseGlb(bytes, displayName)
            if (parsed != null) {
                current = parsed
                _state.value = parsed
                Log.d(TAG, "Restored saved GLB car '$displayName' (${parsed.triangleCount} tris, ${parsed.parts.size} parts)")
            }
        }.onFailure {
            Log.w(TAG, "Failed restoring saved GLB car", it)
        }
    }

    fun loadFromUri(context: Context, uri: Uri, displayNameHint: String?): Result<LoadedCustomCar> {
        return try {
            val appCtx = context.applicationContext
            val bytes = appCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalArgumentException("Unable to read selected file"))
            if (bytes.size < 20) {
                return Result.failure(IllegalArgumentException("File is empty or too small"))
            }

            val cleanName = displayNameHint
                ?.substringAfterLast('/')
                ?.substringBeforeLast('.')
                ?.take(24)
                ?.ifBlank { "Custom Car" }
                ?: "Custom Car"

            val parsed = if (GlbModelLoader.isGlbBinary(bytes)) {
                GlbModelLoader.parseGlb(bytes, cleanName)
                    ?: return Result.failure(IllegalArgumentException("GLB contains no valid 3D triangles"))
            } else {
                val objMesh = ObjModelLoader.parseBytes(bytes, targetLengthMeters = 4.95f)
                    ?: return Result.failure(IllegalArgumentException("Please select a valid glTF 2.0 (.glb) or .obj car model"))
                LoadedCustomCar(
                    fileName = cleanName,
                    meshData = objMesh,
                    triangleCount = objMesh.vertexCount / 3,
                    version = System.currentTimeMillis(),
                    includesWheels = true,
                    parts = listOf(CarMeshPart(mesh = objMesh, uvBuffer = null, textureBitmap = null, textureKey = -1))
                )
            }

            runCatching {
                val dir = File(appCtx.filesDir, CUSTOM_DIR).apply { mkdirs() }
                if (GlbModelLoader.isGlbBinary(bytes)) {
                    File(dir, SAVED_GLB_FILE).writeBytes(bytes)
                    File(dir, SAVED_META_FILE).writeText(cleanName)
                }
            }.onFailure {
                Log.w(TAG, "Could not persist custom car copy", it)
            }

            current = parsed
            _state.value = parsed
            Result.success(parsed)
        } catch (e: OutOfMemoryError) {
            Log.e(TAG, "GLB file too large for memory", e)
            Result.failure(IllegalArgumentException("GLB file is too large. Please use a lighter model (under ~30 MB)."))
        } catch (e: Exception) {
            Log.e(TAG, "Failed loading custom model", e)
            Result.failure(IllegalArgumentException(e.message ?: "Failed to parse 3D model"))
        }
    }

    fun clear(context: Context) {
        current = null
        _state.value = null
        runCatching {
            val dir = File(context.applicationContext.filesDir, CUSTOM_DIR)
            File(dir, SAVED_GLB_FILE).delete()
            File(dir, SAVED_META_FILE).delete()
        }
    }
}

/**
 * Dependency-free binary glTF 2.0 (.glb) parser extracting:
 *  - Node hierarchy transforms (matrix / TRS + quaternion)
 *  - Real embedded PBR baseColorTextures (PNG/JPEG from BIN chunk or base64 data URI)
 *  - TEXCOORD_0 UVs for sharp per-pixel textured rendering
 *  - COLOR_0 vertex colors (float / ubyte / ushort normalized)
 *  - Linear-to-sRGB baseColorFactor conversion so dark paints stay vibrant
 */
object GlbModelLoader {
    private const val TAG = "GlbModelLoader"
    private const val GLB_MAGIC = 0x46546C67 // "glTF"
    private const val CHUNK_TYPE_JSON = 0x4E4F534A // "JSON"
    private const val CHUNK_TYPE_BIN = 0x004E4942 // "BIN\0"
    private const val COMPONENT_BYTE = 5120
    private const val COMPONENT_UBYTE = 5121
    private const val COMPONENT_SHORT = 5122
    private const val COMPONENT_USHORT = 5123
    private const val COMPONENT_UINT = 5125
    private const val COMPONENT_FLOAT = 5126
    private const val MAX_TRIANGLES = 36_000
    private const val MAX_TEXTURE_DIM = 1024

    fun isGlbBinary(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        val bb = ByteBuffer.wrap(bytes, 0, 12).order(ByteOrder.LITTLE_ENDIAN)
        return bb.getInt() == GLB_MAGIC && bb.getInt() == 2
    }

    private data class RawTri(
        val x1: Float, val y1: Float, val z1: Float, val nx1: Float, val ny1: Float, val nz1: Float, val u1: Float, val v1: Float, val r1: Float, val g1: Float, val b1: Float, val a1: Float,
        val x2: Float, val y2: Float, val z2: Float, val nx2: Float, val ny2: Float, val nz2: Float, val u2: Float, val v2: Float, val r2: Float, val g2: Float, val b2: Float, val a2: Float,
        val x3: Float, val y3: Float, val z3: Float, val nx3: Float, val ny3: Float, val nz3: Float, val u3: Float, val v3: Float, val r3: Float, val g3: Float, val b3: Float, val a3: Float,
        val mat: Float,
        val texKey: Int
    )

    private data class MaterialInfo(
        val r: Float, val g: Float, val b: Float, val a: Float,
        val mat: Float,
        val texKey: Int // -1 when untextured
    )

    private fun linearToSrgb(c: Float): Float =
        c.coerceIn(0f, 1f).pow(1f / 2.2f).coerceIn(0f, 1f)

    fun parseGlb(
        bytes: ByteArray,
        displayName: String,
        targetLengthMeters: Float = 4.95f
    ): LoadedCustomCar? {
        if (!isGlbBinary(bytes)) return null
        val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        buf.position(12)

        var jsonText: String? = null
        var binOffset = 0
        var binLength = 0

        while (buf.remaining() >= 8) {
            val chunkLen = buf.getInt()
            val chunkType = buf.getInt()
            val start = buf.position()
            if (chunkLen < 0 || start + chunkLen > bytes.size) break
            when (chunkType) {
                CHUNK_TYPE_JSON -> jsonText = String(bytes, start, chunkLen, Charsets.UTF_8)
                CHUNK_TYPE_BIN -> {
                    binOffset = start
                    binLength = chunkLen
                }
            }
            buf.position(start + chunkLen)
        }

        val json = jsonText?.let { JSONObject(it) } ?: return null
        if (binLength <= 0) return null

        val binSlice = ByteBuffer.wrap(bytes, binOffset, binLength).order(ByteOrder.LITTLE_ENDIAN)
        val bufferViews = json.optJSONArray("bufferViews") ?: JSONArray()
        val accessors = json.optJSONArray("accessors") ?: JSONArray()
        val meshes = json.optJSONArray("meshes") ?: JSONArray()
        val nodes = json.optJSONArray("nodes") ?: JSONArray()
        val texturesJson = json.optJSONArray("textures")
        val imagesJson = json.optJSONArray("images")

        // Decode embedded textures safely on demand (only baseColorTexture indices actually referenced!)
        val materialsJson = json.optJSONArray("materials")
        val referencedTexIndices = HashSet<Int>()
        if (materialsJson != null) {
            for (i in 0 until materialsJson.length()) {
                val pbr = materialsJson.optJSONObject(i)?.optJSONObject("pbrMetallicRoughness")
                val texIdx = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
                if (texIdx >= 0) referencedTexIndices.add(texIdx)
            }
        }
        val decodedTextures = HashMap<Int, Bitmap>()
        for (texIdx in referencedTexIndices) {
            val texObj = texturesJson?.optJSONObject(texIdx) ?: continue
            val imgIdx = texObj.optInt("source", -1)
            val imgObj = imagesJson?.optJSONObject(imgIdx) ?: continue
            val bmp = decodeEmbeddedImage(imgObj, bufferViews, binSlice)
            if (bmp != null) {
                decodedTextures[texIdx] = bmp
            }
        }

        val materials = parseMaterials(materialsJson, decodedTextures.keys)

        // Count total triangles for smooth uniform downsampling if model is massive
        var totalTrisEstimate = 0
        for (mi in 0 until meshes.length()) {
            val prims = meshes.getJSONObject(mi).optJSONArray("primitives") ?: continue
            for (pi in 0 until prims.length()) {
                val prim = prims.getJSONObject(pi)
                if (prim.optInt("mode", 4) != 4) continue
                val idxAcc = prim.optInt("indices", -1)
                val count = if (idxAcc >= 0) {
                    accessors.optJSONObject(idxAcc)?.optInt("count", 0) ?: 0
                } else {
                    val posAcc = prim.optJSONObject("attributes")?.optInt("POSITION", -1) ?: -1
                    if (posAcc >= 0) accessors.optJSONObject(posAcc)?.optInt("count", 0) ?: 0 else 0
                }
                totalTrisEstimate += count / 3
            }
        }
        val triStep = max(1, (totalTrisEstimate + MAX_TRIANGLES - 1) / MAX_TRIANGLES)

        val collected = ArrayList<RawTri>(min(MAX_TRIANGLES, max(256, totalTrisEstimate / triStep)))
        val identity = FloatArray(16).also { android.opengl.Matrix.setIdentityM(it, 0) }

        fun visitNode(nodeIdx: Int, parentMat: FloatArray) {
            if (collected.size >= MAX_TRIANGLES || nodeIdx !in 0 until nodes.length()) return
            val node = nodes.getJSONObject(nodeIdx)
            val localMat = buildNodeMatrix(node)
            val worldMat = FloatArray(16)
            android.opengl.Matrix.multiplyMM(worldMat, 0, parentMat, 0, localMat, 0)

            val meshIdx = node.optInt("mesh", -1)
            if (meshIdx in 0 until meshes.length()) {
                val prims = meshes.getJSONObject(meshIdx).optJSONArray("primitives") ?: JSONArray()
                for (pi in 0 until prims.length()) {
                    if (collected.size >= MAX_TRIANGLES) break
                    val prim = prims.getJSONObject(pi)
                    if (prim.optInt("mode", 4) != 4) continue
                    val matIdx = prim.optInt("material", -1)
                    val matInfo = materials.getOrElse(matIdx) {
                        MaterialInfo(0.86f, 0.88f, 0.92f, 1f, 1f, -1)
                    }
                    extractPrimitiveTriangles(
                        prim = prim,
                        matInfo = matInfo,
                        worldMat = worldMat,
                        accessors = accessors,
                        bufferViews = bufferViews,
                        bin = binSlice,
                        triStep = triStep,
                        out = collected
                    )
                }
            }

            val children = node.optJSONArray("children") ?: return
            for (ci in 0 until children.length()) {
                visitNode(children.getInt(ci), worldMat)
            }
        }

        val scenes = json.optJSONArray("scenes")
        val sceneIdx = json.optInt("scene", 0)
        if (scenes != null && sceneIdx in 0 until scenes.length()) {
            val roots = scenes.getJSONObject(sceneIdx).optJSONArray("nodes") ?: JSONArray()
            for (ri in 0 until roots.length()) {
                visitNode(roots.getInt(ri), identity)
            }
        } else {
            for (ni in 0 until nodes.length()) {
                visitNode(ni, identity)
            }
        }

        if (collected.isEmpty()) return null

        // Normalize bounds: center X/Z, sit tires flush on Y=0, align longest axis along +Z
        var minX = Float.MAX_VALUE; var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE; var maxY = -Float.MAX_VALUE
        var minZ = Float.MAX_VALUE; var maxZ = -Float.MAX_VALUE
        for (t in collected) {
            minX = min(minX, min(t.x1, min(t.x2, t.x3))); maxX = max(maxX, max(t.x1, max(t.x2, t.x3)))
            minY = min(minY, min(t.y1, min(t.y2, t.y3))); maxY = max(maxY, max(t.y1, max(t.y2, t.y3)))
            minZ = min(minZ, min(t.z1, min(t.z2, t.z3))); maxZ = max(maxZ, max(t.z1, max(t.z2, t.z3)))
        }

        val spanX = (maxX - minX).coerceAtLeast(0.001f)
        val spanZ = (maxZ - minZ).coerceAtLeast(0.001f)
        val swapXZ = spanX > spanZ * 1.15f
        val longest = max(spanX, spanZ)
        val scale = targetLengthMeters / longest
        val cx = (minX + maxX) * 0.5f
        val cz = (minZ + maxZ) * 0.5f

        fun px(x: Float, z: Float) = (if (swapXZ) z - cz else x - cx) * scale
        fun py(y: Float) = (y - minY) * scale
        fun pz(x: Float, z: Float) = (if (swapXZ) -(x - cx) else z - cz) * scale
        fun nx(x: Float, z: Float) = if (swapXZ) z else x
        fun nz(x: Float, z: Float) = if (swapXZ) -x else z

        // Group triangles by texture key (-1 = vertex-colored / solid material, >=0 = embedded baseColorTexture)
        val grouped = LinkedHashMap<Int, ArrayList<RawTri>>()
        val fallbackBuilder = MeshBuilder(11 * collected.size * 3)
        for (t in collected) {
            grouped.getOrPut(t.texKey) { ArrayList() }.add(t)
            fallbackBuilder.vertex(px(t.x1, t.z1), py(t.y1), pz(t.x1, t.z1), nx(t.nx1, t.nz1), t.ny1, nz(t.nx1, t.nz1), t.r1, t.g1, t.b1, t.a1, t.mat)
            fallbackBuilder.vertex(px(t.x2, t.z2), py(t.y2), pz(t.x2, t.z2), nx(t.nx2, t.nz2), t.ny2, nz(t.nx2, t.nz2), t.r2, t.g2, t.b2, t.a2, t.mat)
            fallbackBuilder.vertex(px(t.x3, t.z3), py(t.y3), pz(t.x3, t.z3), nx(t.nx3, t.nz3), t.ny3, nz(t.nx3, t.nz3), t.r3, t.g3, t.b3, t.a3, t.mat)
        }

        val parts = ArrayList<CarMeshPart>(grouped.size)
        for ((texKey, tris) in grouped) {
            val b = MeshBuilder(11 * tris.size * 3)
            val bmp = if (texKey >= 0) decodedTextures[texKey] else null
            val uvBuf = if (bmp != null) {
                ByteBuffer.allocateDirect(tris.size * 6 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
            } else null

            for (t in tris) {
                b.vertex(px(t.x1, t.z1), py(t.y1), pz(t.x1, t.z1), nx(t.nx1, t.nz1), t.ny1, nz(t.nx1, t.nz1), t.r1, t.g1, t.b1, t.a1, t.mat)
                b.vertex(px(t.x2, t.z2), py(t.y2), pz(t.x2, t.z2), nx(t.nx2, t.nz2), t.ny2, nz(t.nx2, t.nz2), t.r2, t.g2, t.b2, t.a2, t.mat)
                b.vertex(px(t.x3, t.z3), py(t.y3), pz(t.x3, t.z3), nx(t.nx3, t.nz3), t.ny3, nz(t.nx3, t.nz3), t.r3, t.g3, t.b3, t.a3, t.mat)
                if (uvBuf != null) {
                    uvBuf.put(t.u1); uvBuf.put(t.v1)
                    uvBuf.put(t.u2); uvBuf.put(t.v2)
                    uvBuf.put(t.u3); uvBuf.put(t.v3)
                }
            }
            uvBuf?.position(0)
            parts.add(CarMeshPart(mesh = b.build(), uvBuffer = uvBuf, textureBitmap = bmp, textureKey = if (bmp != null) texKey else -1))
        }

        Log.d(TAG, "Loaded '$displayName': ${collected.size} tris, ${parts.size} parts, ${decodedTextures.size} textures")
        return LoadedCustomCar(
            fileName = displayName,
            meshData = fallbackBuilder.build(),
            triangleCount = collected.size,
            version = System.currentTimeMillis(),
            includesWheels = true,
            lengthMeters = targetLengthMeters,
            parts = parts
        )
    }

    private fun decodeEmbeddedImage(imgObj: JSONObject, views: JSONArray, bin: ByteBuffer): Bitmap? {
        return runCatching {
            val rawBytes: ByteArray = when {
                imgObj.has("bufferView") -> {
                    val bvIdx = imgObj.optInt("bufferView", -1)
                    if (bvIdx !in 0 until views.length()) return null
                    val bv = views.getJSONObject(bvIdx)
                    val offset = bv.optInt("byteOffset", 0)
                    val length = bv.optInt("byteLength", 0)
                    if (length <= 0 || offset < 0 || offset + length > bin.limit()) return null
                    val out = ByteArray(length)
                    System.arraycopy(bin.array(), bin.arrayOffset() + offset, out, 0, length)
                    out
                }
                imgObj.has("uri") -> {
                    val uri = imgObj.optString("uri", "")
                    val comma = uri.indexOf(',')
                    if (uri.startsWith("data:") && comma > 0) {
                        Base64.decode(uri.substring(comma + 1), Base64.DEFAULT)
                    } else {
                        return null
                    }
                }
                else -> return null
            }

            // Bounds pass first to avoid OOM on huge 4K car textures
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxDim = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxDim / sampleSize > MAX_TEXTURE_DIM) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
        }.onFailure {
            Log.w(TAG, "Skipping unreadable embedded GLB texture", it)
        }.getOrNull()
    }

    private fun parseMaterials(arr: JSONArray?, availableTexKeys: Set<Int>): List<MaterialInfo> {
        if (arr == null) return emptyList()
        val list = ArrayList<MaterialInfo>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").lowercase()
            val pbr = obj.optJSONObject("pbrMetallicRoughness")
            val bc = pbr?.optJSONArray("baseColorFactor")
            val rLin = bc?.optDouble(0, 1.0)?.toFloat() ?: 1.0f
            val gLin = bc?.optDouble(1, 1.0)?.toFloat() ?: 1.0f
            val bLin = bc?.optDouble(2, 1.0)?.toFloat() ?: 1.0f
            val a = bc?.optDouble(3, 1.0)?.toFloat() ?: 1.0f

            // Convert linear glTF PBR factors -> sRGB so colors don't look crushed or muddy
            val r = linearToSrgb(rLin)
            val g = linearToSrgb(gLin)
            val b = linearToSrgb(bLin)

            val texIdx = pbr?.optJSONObject("baseColorTexture")?.optInt("index", -1) ?: -1
            val resolvedTexKey = if (texIdx in availableTexKeys) texIdx else -1

            val metallic = pbr?.optDouble("metallicFactor", 0.35)?.toFloat() ?: 0.35f
            val roughness = pbr?.optDouble("roughnessFactor", 0.38)?.toFloat() ?: 0.38f
            val emissive = obj.optJSONArray("emissiveFactor")
            val isEmissive = emissive != null &&
                (emissive.optDouble(0) + emissive.optDouble(1) + emissive.optDouble(2)) > 0.45

            val matId = when {
                isEmissive || name.contains("headlight") || name.contains("taillight") || name.contains("brake_light") -> 2f
                a < 0.85f || name.contains("glass") || name.contains("windshield") || name.contains("window") || name.contains("visor") -> 3f
                name.contains("tire") || name.contains("tyre") || name.contains("rubber") || name.contains("matte") -> 0f
                metallic > 0.72f && roughness < 0.38f -> 4f
                roughness < 0.62f -> 1f
                else -> 0f
            }
            list.add(MaterialInfo(r, g, b, a.coerceIn(0.32f, 1f), matId, resolvedTexKey))
        }
        return list
    }

    private fun buildNodeMatrix(node: JSONObject): FloatArray {
        val m = FloatArray(16)
        val matrixArr = node.optJSONArray("matrix")
        if (matrixArr != null && matrixArr.length() == 16) {
            for (i in 0 until 16) m[i] = matrixArr.getDouble(i).toFloat()
            return m
        }
        android.opengl.Matrix.setIdentityM(m, 0)
        val t = node.optJSONArray("translation")
        if (t != null && t.length() == 3) {
            android.opengl.Matrix.translateM(m, 0, t.getDouble(0).toFloat(), t.getDouble(1).toFloat(), t.getDouble(2).toFloat())
        }
        val rot = node.optJSONArray("rotation")
        if (rot != null && rot.length() == 4) {
            val qx = rot.getDouble(0).toFloat()
            val qy = rot.getDouble(1).toFloat()
            val qz = rot.getDouble(2).toFloat()
            val qw = rot.getDouble(3).toFloat()
            val qMat = quatToMatrix(qx, qy, qz, qw)
            val tmp = FloatArray(16)
            android.opengl.Matrix.multiplyMM(tmp, 0, m, 0, qMat, 0)
            System.arraycopy(tmp, 0, m, 0, 16)
        }
        val s = node.optJSONArray("scale")
        if (s != null && s.length() == 3) {
            android.opengl.Matrix.scaleM(m, 0, s.getDouble(0).toFloat(), s.getDouble(1).toFloat(), s.getDouble(2).toFloat())
        }
        return m
    }

    private fun quatToMatrix(x: Float, y: Float, z: Float, w: Float): FloatArray {
        val xx = x * x; val yy = y * y; val zz = z * z
        val xy = x * y; val xz = x * z; val yz = y * z
        val wx = w * x; val wy = w * y; val wz = w * z
        return floatArrayOf(
            1f - 2f * (yy + zz), 2f * (xy + wz),      2f * (xz - wy),      0f,
            2f * (xy - wz),      1f - 2f * (xx + zz), 2f * (yz + wx),      0f,
            2f * (xz + wy),      2f * (yz - wx),      1f - 2f * (xx + yy), 0f,
            0f,                  0f,                  0f,                  1f
        )
    }

    private fun extractPrimitiveTriangles(
        prim: JSONObject,
        matInfo: MaterialInfo,
        worldMat: FloatArray,
        accessors: JSONArray,
        bufferViews: JSONArray,
        bin: ByteBuffer,
        triStep: Int,
        out: MutableList<RawTri>
    ) {
        val attrs = prim.optJSONObject("attributes") ?: return
        val posIdx = attrs.optInt("POSITION", -1)
        if (posIdx < 0) return
        val posAcc = accessors.optJSONObject(posIdx) ?: return
        val posCount = posAcc.optInt("count", 0)
        if (posCount < 3) return

        val positions = readVec3Floats(posAcc, bufferViews, bin) ?: return
        val normIdx = attrs.optInt("NORMAL", -1)
        val normals = if (normIdx >= 0) {
            accessors.optJSONObject(normIdx)?.let { readVec3Floats(it, bufferViews, bin) }
        } else null

        val uvIdx = attrs.optInt("TEXCOORD_0", -1)
        val uvs = if (uvIdx >= 0 && matInfo.texKey >= 0) {
            accessors.optJSONObject(uvIdx)?.let { readVec2Floats(it, bufferViews, bin) }
        } else null
        val effectiveTexKey = if (uvs != null && matInfo.texKey >= 0) matInfo.texKey else -1

        val colorIdx = attrs.optInt("COLOR_0", -1)
        val vColors = if (colorIdx >= 0) {
            accessors.optJSONObject(colorIdx)?.let { readColorsRgba(it, bufferViews, bin) }
        } else null

        val idxAccIdx = prim.optInt("indices", -1)
        val indices: IntArray = if (idxAccIdx >= 0) {
            val acc = accessors.optJSONObject(idxAccIdx) ?: return
            readIndices(acc, bufferViews, bin) ?: return
        } else {
            IntArray(posCount) { it }
        }

        val triCount = indices.size / 3
        val vTmp = FloatArray(4)
        val oTmp = FloatArray(4)
        fun xformPos(i: Int): Triple<Float, Float, Float> {
            vTmp[0] = positions[i * 3]
            vTmp[1] = positions[i * 3 + 1]
            vTmp[2] = positions[i * 3 + 2]
            vTmp[3] = 1f
            android.opengl.Matrix.multiplyMV(oTmp, 0, worldMat, 0, vTmp, 0)
            return Triple(oTmp[0], oTmp[1], oTmp[2])
        }
        fun xformNorm(i: Int): Triple<Float, Float, Float> {
            vTmp[0] = normals!![i * 3]
            vTmp[1] = normals[i * 3 + 1]
            vTmp[2] = normals[i * 3 + 2]
            vTmp[3] = 0f
            android.opengl.Matrix.multiplyMV(oTmp, 0, worldMat, 0, vTmp, 0)
            val len = sqrt(oTmp[0] * oTmp[0] + oTmp[1] * oTmp[1] + oTmp[2] * oTmp[2]).coerceAtLeast(1e-5f)
            return Triple(oTmp[0] / len, oTmp[1] / len, oTmp[2] / len)
        }
        fun col(i: Int, cOff: Int, factor: Float): Float =
            if (vColors != null && i * 4 + cOff < vColors.size) (vColors[i * 4 + cOff] * factor).coerceIn(0f, 1f) else factor

        var ti = 0
        while (ti < triCount && out.size < MAX_TRIANGLES) {
            val i1 = indices[ti * 3]
            val i2 = indices[ti * 3 + 1]
            val i3 = indices[ti * 3 + 2]
            if (i1 in 0 until posCount && i2 in 0 until posCount && i3 in 0 until posCount) {
                val p1 = xformPos(i1); val p2 = xformPos(i2); val p3 = xformPos(i3)
                val (n1, n2, n3) = if (normals != null && normals.size >= posCount * 3) {
                    Triple(xformNorm(i1), xformNorm(i2), xformNorm(i3))
                } else {
                    val ux = p2.first - p1.first; val uy = p2.second - p1.second; val uz = p2.third - p1.third
                    val vx = p3.first - p1.first; val vy = p3.second - p1.second; val vz = p3.third - p1.third
                    var nx = uy * vz - uz * vy
                    var ny = uz * vx - ux * vz
                    var nz = ux * vy - uy * vx
                    val l = sqrt(nx * nx + ny * ny + nz * nz).coerceAtLeast(1e-5f)
                    nx /= l; ny /= l; nz /= l
                    val fn = Triple(nx, ny, nz)
                    Triple(fn, fn, fn)
                }
                val u1 = if (uvs != null && i1 * 2 + 1 < uvs.size) uvs[i1 * 2] else 0f
                val v1 = if (uvs != null && i1 * 2 + 1 < uvs.size) uvs[i1 * 2 + 1] else 0f
                val u2 = if (uvs != null && i2 * 2 + 1 < uvs.size) uvs[i2 * 2] else 0f
                val v2 = if (uvs != null && i2 * 2 + 1 < uvs.size) uvs[i2 * 2 + 1] else 0f
                val u3 = if (uvs != null && i3 * 2 + 1 < uvs.size) uvs[i3 * 2] else 0f
                val v3 = if (uvs != null && i3 * 2 + 1 < uvs.size) uvs[i3 * 2 + 1] else 0f

                out.add(
                    RawTri(
                        p1.first, p1.second, p1.third, n1.first, n1.second, n1.third, u1, v1, col(i1, 0, matInfo.r), col(i1, 1, matInfo.g), col(i1, 2, matInfo.b), col(i1, 3, matInfo.a),
                        p2.first, p2.second, p2.third, n2.first, n2.second, n2.third, u2, v2, col(i2, 0, matInfo.r), col(i2, 1, matInfo.g), col(i2, 2, matInfo.b), col(i2, 3, matInfo.a),
                        p3.first, p3.second, p3.third, n3.first, n3.second, n3.third, u3, v3, col(i3, 0, matInfo.r), col(i3, 1, matInfo.g), col(i3, 2, matInfo.b), col(i3, 3, matInfo.a),
                        matInfo.mat,
                        effectiveTexKey
                    )
                )
            }
            ti += triStep
        }
    }

    private fun readVec3Floats(acc: JSONObject, views: JSONArray, bin: ByteBuffer): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until views.length()) return null
        val bv = views.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        if (acc.optInt("componentType", COMPONENT_FLOAT) != COMPONENT_FLOAT) return null
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", 12).let { if (it <= 0) 12 else it }
        val result = FloatArray(count * 3)
        val sliceLimit = bin.limit()
        val reader = ByteBuffer.wrap(bin.array(), bin.arrayOffset(), sliceLimit).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val pos = baseOffset + i * stride
            if (pos + 12 > sliceLimit) break
            result[i * 3] = reader.getFloat(pos)
            result[i * 3 + 1] = reader.getFloat(pos + 4)
            result[i * 3 + 2] = reader.getFloat(pos + 8)
        }
        return result
    }

    private fun readVec2Floats(acc: JSONObject, views: JSONArray, bin: ByteBuffer): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until views.length()) return null
        val bv = views.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val compType = acc.optInt("componentType", COMPONENT_FLOAT)
        val elemSize = when (compType) {
            COMPONENT_FLOAT -> 4
            COMPONENT_USHORT -> 2
            COMPONENT_UBYTE -> 1
            else -> return null
        }
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", elemSize * 2).let { if (it <= 0) elemSize * 2 else it }
        val result = FloatArray(count * 2)
        val sliceLimit = bin.limit()
        val reader = ByteBuffer.wrap(bin.array(), bin.arrayOffset(), sliceLimit).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val pos = baseOffset + i * stride
            if (pos + elemSize * 2 > sliceLimit) break
            result[i * 2] = readNormOrFloat(reader, pos, compType)
            result[i * 2 + 1] = readNormOrFloat(reader, pos + elemSize, compType)
        }
        return result
    }

    private fun readColorsRgba(acc: JSONObject, views: JSONArray, bin: ByteBuffer): FloatArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until views.length()) return null
        val bv = views.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val type = acc.optString("type", "VEC3")
        val comps = if (type == "VEC4") 4 else 3
        val compType = acc.optInt("componentType", COMPONENT_FLOAT)
        val elemSize = when (compType) {
            COMPONENT_FLOAT -> 4
            COMPONENT_USHORT -> 2
            COMPONENT_UBYTE -> 1
            else -> return null
        }
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val stride = bv.optInt("byteStride", elemSize * comps).let { if (it <= 0) elemSize * comps else it }
        val result = FloatArray(count * 4)
        val sliceLimit = bin.limit()
        val reader = ByteBuffer.wrap(bin.array(), bin.arrayOffset(), sliceLimit).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val pos = baseOffset + i * stride
            if (pos + elemSize * comps > sliceLimit) break
            result[i * 4] = linearToSrgb(readNormOrFloat(reader, pos, compType))
            result[i * 4 + 1] = linearToSrgb(readNormOrFloat(reader, pos + elemSize, compType))
            result[i * 4 + 2] = linearToSrgb(readNormOrFloat(reader, pos + elemSize * 2, compType))
            result[i * 4 + 3] = if (comps == 4) readNormOrFloat(reader, pos + elemSize * 3, compType) else 1f
        }
        return result
    }

    private fun readNormOrFloat(reader: ByteBuffer, pos: Int, compType: Int): Float = when (compType) {
        COMPONENT_FLOAT -> reader.getFloat(pos)
        COMPONENT_USHORT -> (reader.getShort(pos).toInt() and 0xFFFF) / 65535f
        COMPONENT_UBYTE -> (reader.get(pos).toInt() and 0xFF) / 255f
        else -> 1f
    }

    private fun readIndices(acc: JSONObject, views: JSONArray, bin: ByteBuffer): IntArray? {
        val bvIdx = acc.optInt("bufferView", -1)
        if (bvIdx !in 0 until views.length()) return null
        val bv = views.getJSONObject(bvIdx)
        val count = acc.optInt("count", 0)
        val compType = acc.optInt("componentType", COMPONENT_USHORT)
        val baseOffset = bv.optInt("byteOffset", 0) + acc.optInt("byteOffset", 0)
        val elemSize = when (compType) {
            COMPONENT_BYTE, COMPONENT_UBYTE -> 1
            COMPONENT_SHORT, COMPONENT_USHORT -> 2
            COMPONENT_UINT -> 4
            else -> return null
        }
        val stride = bv.optInt("byteStride", elemSize).let { if (it <= 0) elemSize else it }
        val result = IntArray(count)
        val sliceLimit = bin.limit()
        val reader = ByteBuffer.wrap(bin.array(), bin.arrayOffset(), sliceLimit).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
            val pos = baseOffset + i * stride
            if (pos + elemSize > sliceLimit) break
            result[i] = when (compType) {
                COMPONENT_BYTE, COMPONENT_UBYTE -> reader.get(pos).toInt() and 0xFF
                COMPONENT_SHORT, COMPONENT_USHORT -> reader.getShort(pos).toInt() and 0xFFFF
                COMPONENT_UINT -> reader.getInt(pos)
                else -> 0
            }
        }
        return result
    }
}
