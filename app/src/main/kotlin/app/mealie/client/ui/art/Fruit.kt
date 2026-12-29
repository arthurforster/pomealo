package app.mealie.client.ui.art

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser

private class Layer(d: String, val fill: Brush) { val path: Path = PathParser().parsePathString(d).toPath() }

/** Gezeichnetes Obst und Gemüse, in jeder Größe scharf. Jede Zeichnung liegt in einem Feld von 200 mal 200. */
class Fruit private constructor(private val tint: Color, private val layers: List<Layer>) {
    private val glow = Brush.radialGradient(listOf(tint.copy(alpha = 0.42f), tint.copy(alpha = 0f)), Offset.Zero, 100f)

    fun DrawScope.draw(center: Offset, size: Float, degrees: Float) {
        withTransform({ translate(center.x, center.y + size * 0.16f); scale(size * 0.0062f, size * 0.0062f, Offset.Zero) }) { drawCircle(glow, 100f, Offset.Zero) }
        withTransform({ translate(center.x, center.y); rotate(degrees, Offset.Zero); scale(size / 200f, size / 200f, Offset.Zero); translate(-100f, -100f) }) {
            layers.forEach { drawPath(it.path, it.fill) }
        }
    }

    companion object {
        val Tomato by lazy {
            Fruit(Color(0xFFFF4A2B), listOf(
                Layer("M100 40 C122 28 160 32 178 62 C196 92 191 138 163 163 C146 179 122 183 100 183 C78 183 54 179 37 163 C9 138 4 92 22 62 C40 32 78 28 100 40 Z", Brush.radialGradient(0f to Color(0xFFFF8A5C), 0.42f to Color(0xFFFA4B2A), 1f to Color(0xFFC31A1C), center = Offset(70.0f, 72.0f), radius = 140.0f)),
                Layer("M100 40 C122 28 160 32 178 62 C196 92 191 138 163 163 C146 179 122 183 100 183 C78 183 54 179 37 163 C9 138 4 92 22 62 C40 32 78 28 100 40 Z", Brush.radialGradient(0.72f to Color(0x007A0A12), 1f to Color(0x617A0A12), center = Offset(100.0f, 100.0f), radius = 108.0f)),
                Layer("M100 44 C74 62 62 120 88 183 C60 178 34 118 66 60 C78 46 90 42 100 44 Z", Brush.linearGradient(0f to Color(0x12FFFFFF), 1f to Color(0x00FFFFFF), start = Offset(60.0f, 60.0f), end = Offset(92.0f, 120.0f))),
                Layer("M100 40 C122 28 160 32 178 62 C196 92 191 138 163 163 C146 179 122 183 100 183 C78 183 54 179 37 163 C9 138 4 92 22 62 C40 32 78 28 100 40 Z", Brush.radialGradient(0f to Color(0x736A0810), 1f to Color(0x006A0810), center = Offset(100.0f, 54.0f), radius = 52.0f)),
                Layer("M100 40 C122 28 160 32 178 62 C196 92 191 138 163 163 C146 179 122 183 100 183 C78 183 54 179 37 163 C9 138 4 92 22 62 C40 32 78 28 100 40 Z", Brush.radialGradient(0f to Color(0x6BFFFFFF), 1f to Color(0x00FFFFFF), center = Offset(132.0f, 176.0f), radius = 66.0f)),
                Layer("M100 40 C122 28 160 32 178 62 C196 92 191 138 163 163 C146 179 122 183 100 183 C78 183 54 179 37 163 C9 138 4 92 22 62 C40 32 78 28 100 40 Z", Brush.radialGradient(0f to Color(0xCCFFFFFF), 1f to Color(0x00FFFFFF), center = Offset(56.0f, 84.0f), radius = 40.0f)),
                Layer("M 42 88.2 C 38.5 85.5 39.3 78.7 43.7 73.1 C 48.1 67.4 54.5 65 58 67.8 C 61.5 70.5 60.7 77.3 56.3 82.9 C 51.9 88.6 45.5 91 42 88.2 Z", Brush.radialGradient(0f to Color(0xF2FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(50.0f, 78.0f), radius = 14.0f)),
                Layer("M 100 50 C 106.9 44.8 122 44.1 133.7 49.6 C 138.9 51.6 142 54 145.3 55.8 C 141.4 56.6 137.3 58.1 131.5 58.7 C 117.9 61 104 56.6 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(145.3f, 55.8f))),
                Layer("M 103.6 50.5 C 114.7 51.2 125.5 52.6 138.1 54.8 C 125.2 53.9 114.3 52.5 103.6 50.5 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(145.3f, 55.8f))),
                Layer("M 100 50 C 96.5 57 82.7 62.3 68.4 60.6 C 62.4 60.3 58.1 58.9 53.9 58.3 C 57.1 56.3 60.1 53.6 65.2 51.3 C 76.7 45 92.4 45 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(53.9f, 58.3f))),
                Layer("M 96.3 50.7 C 85.5 53.3 74.4 55.3 61.3 56.9 C 74 54 85 52 96.3 50.7 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(53.9f, 58.3f))),
                Layer("M 100 50 C 110.6 50.5 121.8 58.9 123.6 69.5 C 124.8 73.9 124.2 77.4 124.5 80.6 C 120.8 78.8 116.3 77.4 111.7 74.5 C 99.7 68 95.3 56.8 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(124.5f, 80.6f))),
                Layer("M 102 52.4 C 108.7 59.4 114.6 66.8 120.6 75.7 C 112.9 67.5 107 60.1 102 52.4 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(124.5f, 80.6f))),
                Layer("M 100 50 C 104.7 56.3 101.1 66.9 90.1 73.2 C 85.9 76.1 81.8 77.5 78.4 79.2 C 78.5 76.3 77.8 73 78.8 68.9 C 79.9 58.8 90.1 50.7 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(78.4f, 79.2f))),
                Layer("M 98.3 52.3 C 93.9 59.7 88.7 66.7 81.9 74.6 C 87.1 66.1 92.3 59 98.3 52.3 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(78.4f, 79.2f))),
                Layer("M 100 50 C 98 45.6 102 39.1 110 35.9 C 113.2 34.4 116 33.8 118.5 33 C 117.9 34.9 117.9 37 116.6 39.6 C 114.3 46 106.5 50.4 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(118.5f, 33.0f))),
                Layer("M 101.5 48.6 C 105.4 44.3 109.9 40.2 115.5 35.7 C 110.8 40.7 106.4 44.8 101.5 48.6 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(118.5f, 33.0f))),
                Layer("M 100 50 C 93.8 50.5 86 46.5 83.5 40.4 C 82.1 37.9 82 35.8 81.4 34 C 83.7 34.7 86.6 35.2 89.7 36.6 C 97.6 39.5 101.8 45.7 100 50 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 50.0f), end = Offset(81.4f, 34.0f))),
                Layer("M 98.5 48.7 C 93.6 45.2 89.1 41.3 84.3 36.6 C 90 40.8 94.5 44.6 98.5 48.7 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 50.0f), end = Offset(81.4f, 34.0f))),
                Layer("M94 52 C93 36 97 24 108 12 C112 11 117 15 116 19 C108 28 105 38 106 52 C103 56 97 56 94 52 Z", Brush.linearGradient(0f to Color(0xFF9AD653), 1f to Color(0xFF2F7D2E), start = Offset(94.0f, 30.0f), end = Offset(114.0f, 34.0f))),
            ))
        }
        val Avocado by lazy {
            Fruit(Color(0xFF6DB63A), listOf(
                Layer("M100 8 C126 8 136 34 144 62 C153 91 174 108 174 139 C174 173 141 195 100 195 C59 195 26 173 26 139 C26 108 47 91 56 62 C64 34 74 8 100 8 Z", Brush.radialGradient(0f to Color(0xFF7FB848), 0.5f to Color(0xFF3F7D2A), 1f to Color(0xFF1F4A1C), center = Offset(70.0f, 50.0f), radius = 170.0f)),
                Layer("M 100 19.3 C 123 19.3 131.9 42.3 138.9 67.1 C 146.9 92.7 165.5 107.8 165.5 135.2 C 165.5 165.3 136.3 184.8 100 184.8 C 63.7 184.8 34.5 165.3 34.5 135.2 C 34.5 107.8 53.1 92.7 61.1 67.1 C 68.1 42.3 77 19.3 100 19.3 Z", Brush.radialGradient(0f to Color(0xFFFFF7BE), 0.42f to Color(0xFFF6F1A0), 0.72f to Color(0xFFCBE36B), 1f to Color(0xFF86C441), center = Offset(100.0f, 136.0f), radius = 108.0f)),
                Layer("M 100 19.3 C 123 19.3 131.9 42.3 138.9 67.1 C 146.9 92.7 165.5 107.8 165.5 135.2 C 165.5 165.3 136.3 184.8 100 184.8 C 63.7 184.8 34.5 165.3 34.5 135.2 C 34.5 107.8 53.1 92.7 61.1 67.1 C 68.1 42.3 77 19.3 100 19.3 Z", Brush.radialGradient(0f to Color(0x8CFFFFFF), 1f to Color(0x00FFFFFF), center = Offset(74.0f, 54.0f), radius = 52.0f)),
                Layer("M 57 138 C 57 114.3 76.3 95 100 95 C 123.7 95 143 114.3 143 138 C 143 161.7 123.7 181 100 181 C 76.3 181 57 161.7 57 138 Z", Brush.radialGradient(0.6f to Color(0x578A7A1C), 1f to Color(0x008A7A1C), center = Offset(100.0f, 144.0f), radius = 44.0f)),
                Layer("M 65 137 C 65 117.7 80.7 102 100 102 C 119.3 102 135 117.7 135 137 C 135 156.3 119.3 172 100 172 C 80.7 172 65 156.3 65 137 Z", Brush.radialGradient(0f to Color(0xFFE0A264), 0.45f to Color(0xFFA35F2C), 1f to Color(0xFF56280F), center = Offset(88.0f, 122.0f), radius = 56.0f)),
                Layer("M 65 137 C 65 117.7 80.7 102 100 102 C 119.3 102 135 117.7 135 137 C 135 156.3 119.3 172 100 172 C 80.7 172 65 156.3 65 137 Z", Brush.radialGradient(0f to Color(0x4CFFFFFF), 1f to Color(0x00FFFFFF), center = Offset(112.0f, 164.0f), radius = 24.0f)),
                Layer("M 79.6 129.1 C 76.7 125.7 78.2 119.8 82.9 115.9 C 87.5 112 93.6 111.5 96.4 114.9 C 99.3 118.3 97.8 124.2 93.1 128.1 C 88.5 132 82.4 132.5 79.6 129.1 Z", Brush.radialGradient(0f to Color(0xD9FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(88.0f, 122.0f), radius = 12.0f)),
            ))
        }
        val Lemon by lazy {
            Fruit(Color(0xFFFFC21A), listOf(
                Layer("M10 100 C12 90 24 90 33 76 C49 50 76 37 104 37 C133 37 156 51 168 75 C175 88 187 90 190 100 C187 110 175 112 168 125 C156 149 133 163 104 163 C76 163 49 150 33 124 C24 110 12 110 10 100 Z", Brush.radialGradient(0f to Color(0xFFFFF59A), 0.45f to Color(0xFFFFD52E), 1f to Color(0xFFEE9F05), center = Offset(78.0f, 66.0f), radius = 130.0f)),
                Layer("M10 100 C12 90 24 90 33 76 C49 50 76 37 104 37 C133 37 156 51 168 75 C175 88 187 90 190 100 C187 110 175 112 168 125 C156 149 133 163 104 163 C76 163 49 150 33 124 C24 110 12 110 10 100 Z", Brush.radialGradient(0.68f to Color(0x00B86A00), 1f to Color(0x4CB86A00), center = Offset(100.0f, 98.0f), radius = 96.0f)),
                Layer("M 57.4 120 C 57.4 118.9 58.6 118 60 118 C 61.4 118 62.6 118.9 62.6 120 C 62.6 121.1 61.4 122 60 122 C 58.6 122 57.4 121.1 57.4 120 Z", SolidColor(Color(0x38C98200))),
                Layer("M 79.4 138 C 79.4 136.9 80.6 136 82 136 C 83.4 136 84.6 136.9 84.6 138 C 84.6 139.1 83.4 140 82 140 C 80.6 140 79.4 139.1 79.4 138 Z", SolidColor(Color(0x38C98200))),
                Layer("M 107.4 146 C 107.4 144.9 108.6 144 110 144 C 111.4 144 112.6 144.9 112.6 146 C 112.6 147.1 111.4 148 110 148 C 108.6 148 107.4 147.1 107.4 146 Z", SolidColor(Color(0x38C98200))),
                Layer("M 133.4 132 C 133.4 130.9 134.6 130 136 130 C 137.4 130 138.6 130.9 138.6 132 C 138.6 133.1 137.4 134 136 134 C 134.6 134 133.4 133.1 133.4 132 Z", SolidColor(Color(0x38C98200))),
                Layer("M 147.4 108 C 147.4 106.9 148.6 106 150 106 C 151.4 106 152.6 106.9 152.6 108 C 152.6 109.1 151.4 110 150 110 C 148.6 110 147.4 109.1 147.4 108 Z", SolidColor(Color(0x38C98200))),
                Layer("M 125.4 112 C 125.4 110.9 126.6 110 128 110 C 129.4 110 130.6 110.9 130.6 112 C 130.6 113.1 129.4 114 128 114 C 126.6 114 125.4 113.1 125.4 112 Z", SolidColor(Color(0x38C98200))),
                Layer("M 95.4 122 C 95.4 120.9 96.6 120 98 120 C 99.4 120 100.6 120.9 100.6 122 C 100.6 123.1 99.4 124 98 124 C 96.6 124 95.4 123.1 95.4 122 Z", SolidColor(Color(0x38C98200))),
                Layer("M 69.4 102 C 69.4 100.9 70.6 100 72 100 C 73.4 100 74.6 100.9 74.6 102 C 74.6 103.1 73.4 104 72 104 C 70.6 104 69.4 103.1 69.4 102 Z", SolidColor(Color(0x38C98200))),
                Layer("M 115.4 88 C 115.4 86.9 116.6 86 118 86 C 119.4 86 120.6 86.9 120.6 88 C 120.6 89.1 119.4 90 118 90 C 116.6 90 115.4 89.1 115.4 88 Z", SolidColor(Color(0x38C98200))),
                Layer("M 141.4 84 C 141.4 82.9 142.6 82 144 82 C 145.4 82 146.6 82.9 146.6 84 C 146.6 85.1 145.4 86 144 86 C 142.6 86 141.4 85.1 141.4 84 Z", SolidColor(Color(0x38C98200))),
                Layer("M 91.4 152 C 91.4 150.9 92.6 150 94 150 C 95.4 150 96.6 150.9 96.6 152 C 96.6 153.1 95.4 154 94 154 C 92.6 154 91.4 153.1 91.4 152 Z", SolidColor(Color(0x38C98200))),
                Layer("M 153.4 122 C 153.4 120.9 154.6 120 156 120 C 157.4 120 158.6 120.9 158.6 122 C 158.6 123.1 157.4 124 156 124 C 154.6 124 153.4 123.1 153.4 122 Z", SolidColor(Color(0x38C98200))),
                Layer("M10 100 C12 90 24 90 33 76 C49 50 76 37 104 37 C133 37 156 51 168 75 C175 88 187 90 190 100 C187 110 175 112 168 125 C156 149 133 163 104 163 C76 163 49 150 33 124 C24 110 12 110 10 100 Z", Brush.radialGradient(0f to Color(0x80FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(130.0f, 156.0f), radius = 54.0f)),
                Layer("M10 100 C12 90 24 90 33 76 C49 50 76 37 104 37 C133 37 156 51 168 75 C175 88 187 90 190 100 C187 110 175 112 168 125 C156 149 133 163 104 163 C76 163 49 150 33 124 C24 110 12 110 10 100 Z", Brush.radialGradient(0f to Color(0xD9FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(68.0f, 70.0f), radius = 34.0f)),
                Layer("M 50.1 73.4 C 48.1 70.1 51.7 64.2 58.3 60.1 C 64.8 56 71.8 55.3 73.9 58.6 C 75.9 61.9 72.3 67.8 65.7 71.9 C 59.2 76 52.2 76.7 50.1 73.4 Z", Brush.radialGradient(0f to Color(0xE6FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(62.0f, 66.0f), radius = 15.0f)),
                Layer("M 176 92 C 177.3 78.5 192.7 64.7 211.6 63.1 C 219.4 61.8 225.6 62.8 231.2 62.7 C 227.9 67.2 225.3 72.9 219.8 78.6 C 207.9 93.4 187.9 98.4 176 92 Z", Brush.linearGradient(0f to Color(0xFF2B7A2E), 0.5f to Color(0xFF4FA83A), 1f to Color(0xFFA6E05A), start = Offset(176.0f, 92.0f), end = Offset(230.0f, 62.0f))),
                Layer("M 180.4 89.7 C 193.1 81.5 206.3 74.5 222.4 67.4 C 207.5 76.7 194.2 83.7 180.4 89.7 Z", Brush.linearGradient(0f to Color(0x1AE9FFC0), 0.5f to Color(0x99E9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(176.0f, 92.0f), end = Offset(230.0f, 62.0f))),
            ))
        }
        val Blueberry by lazy {
            Fruit(Color(0xFF4C78F0), listOf(
                Layer("M 14 102 C 14 55.6 52.5 18 100 18 C 147.5 18 186 55.6 186 102 C 186 148.4 147.5 186 100 186 C 52.5 186 14 148.4 14 102 Z", Brush.radialGradient(0f to Color(0xFF9CC2FF), 0.42f to Color(0xFF4F7BEA), 1f to Color(0xFF22318C), center = Offset(66.0f, 72.0f), radius = 140.0f)),
                Layer("M 14 102 C 14 55.6 52.5 18 100 18 C 147.5 18 186 55.6 186 102 C 186 148.4 147.5 186 100 186 C 52.5 186 14 148.4 14 102 Z", Brush.radialGradient(0.7f to Color(0x00101A5A), 1f to Color(0x5C101A5A), center = Offset(100.0f, 102.0f), radius = 92.0f)),
                Layer("M 14 102 C 14 55.6 52.5 18 100 18 C 147.5 18 186 55.6 186 102 C 186 148.4 147.5 186 100 186 C 52.5 186 14 148.4 14 102 Z", Brush.radialGradient(0f to Color(0x66FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(128.0f, 168.0f), radius = 62.0f)),
                Layer("M 14 102 C 14 55.6 52.5 18 100 18 C 147.5 18 186 55.6 186 102 C 186 148.4 147.5 186 100 186 C 52.5 186 14 148.4 14 102 Z", Brush.radialGradient(0f to Color(0xB2FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(52.0f, 88.0f), radius = 38.0f)),
                Layer("M100 42.4 C 104.7 52.6 104.7 52.6 111.8 56 C 119.2 59.1 119.2 59.1 136.1 58.7 C 122.1 64.6 122.1 64.6 119 69.8 C 116.5 75.2 116.5 75.2 122.3 85.1 C 108.9 78.6 108.9 78.6 100 78.4 C 91.1 78.6 91.1 78.6 77.7 85.1 C 83.5 75.2 83.5 75.2 81 69.8 C 77.9 64.6 77.9 64.6 63.9 58.7 C 80.8 59.1 80.8 59.1 88.2 56 C 95.3 52.6 95.3 52.6 100 42.4 Z", Brush.radialGradient(0f to Color(0xFF141D5C), 0.5f to Color(0xFF2B3FA2), 1f to Color(0xFF86A8FA), center = Offset(100.0f, 66.0f), radius = 40.0f)),
                Layer("M 85 66 C 85 61.3 91.7 57.4 100 57.4 C 108.3 57.4 115 61.3 115 66 C 115 70.7 108.3 74.6 100 74.6 C 91.7 74.6 85 70.7 85 66 Z", Brush.radialGradient(0f to Color(0xFF0B1240), 1f to Color(0xFF1B2670), center = Offset(100.0f, 64.0f), radius = 16.0f)),
                Layer("M 41.7 93 C 38.5 90.8 38.8 85 42.3 80 C 45.8 75 51.1 72.8 54.3 75 C 57.5 77.2 57.2 83 53.7 88 C 50.2 93 44.9 95.2 41.7 93 Z", Brush.radialGradient(0f to Color(0xE6FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(48.0f, 84.0f), radius = 12.0f)),
            ))
        }
        val Aubergine by lazy {
            Fruit(Color(0xFF7A4BE0), listOf(
                Layer("M62 58 C84 40 112 46 126 70 C140 96 172 106 180 142 C186 176 152 200 114 192 C70 182 44 148 42 108 C41 88 48 70 62 58 Z", Brush.radialGradient(0f to Color(0xFFB79AFF), 0.38f to Color(0xFF6F3FD0), 1f to Color(0xFF2C1166), center = Offset(84.0f, 92.0f), radius = 130.0f)),
                Layer("M62 58 C84 40 112 46 126 70 C140 96 172 106 180 142 C186 176 152 200 114 192 C70 182 44 148 42 108 C41 88 48 70 62 58 Z", Brush.radialGradient(0.66f to Color(0x001A0540), 1f to Color(0x6B1A0540), center = Offset(112.0f, 122.0f), radius = 96.0f)),
                Layer("M62 58 C84 40 112 46 126 70 C140 96 172 106 180 142 C186 176 152 200 114 192 C70 182 44 148 42 108 C41 88 48 70 62 58 Z", Brush.radialGradient(0f to Color(0x6BFFFFFF), 1f to Color(0x00FFFFFF), center = Offset(148.0f, 184.0f), radius = 54.0f)),
                Layer("M66 92 C64 118 76 146 98 164 C86 140 78 116 80 92 C80 84 68 82 66 92 Z", Brush.linearGradient(0f to Color(0xCCFFFFFF), 1f to Color(0x0DFFFFFF), start = Offset(66.0f, 90.0f), end = Offset(96.0f, 160.0f))),
                Layer("M 74 60 C 80.8 64 84.2 75.1 80.1 85.1 C 78.8 89.4 76.7 92.3 75.3 95.1 C 73.7 92.4 71.4 89.6 69.8 85.5 C 65 75.8 67.5 64.4 74 60 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(74.0f, 60.0f), end = Offset(75.3f, 95.1f))),
                Layer("M 74.1 62.8 C 75.2 71.2 75.5 79.6 75.1 89.5 C 74 79.7 73.7 71.3 74.1 62.8 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(74.0f, 60.0f), end = Offset(75.3f, 95.1f))),
                Layer("M 74 60 C 83.4 57 97.3 62.9 104.1 74.6 C 107.3 79.2 108.5 83.4 110.2 86.9 C 106.2 86.1 101.6 86 96.1 84.2 C 82.6 80.8 73.3 69.4 74 60 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(74.0f, 60.0f), end = Offset(110.2f, 86.9f))),
                Layer("M 76.9 62.2 C 86.2 67.9 94.9 74.4 104.4 82.6 C 93.7 75.8 85 69.3 76.9 62.2 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(74.0f, 60.0f), end = Offset(110.2f, 86.9f))),
                Layer("M 74 60 C 75.9 67 70.5 76.7 60.8 80.9 C 56.9 83 53.5 83.6 50.6 84.7 C 51.4 81.8 51.7 78.5 53.5 74.7 C 56.9 65.1 66.5 59 74 60 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(74.0f, 60.0f), end = Offset(50.6f, 84.7f))),
                Layer("M 72.1 62 C 67 68.4 61.4 74.3 54.3 80.8 C 60.4 73.4 66 67.5 72.1 62 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(74.0f, 60.0f), end = Offset(50.6f, 84.7f))),
                Layer("M 74 60 C 77.4 53.3 88.4 49.1 99 51.8 C 103.4 52.6 106.6 54.3 109.6 55.2 C 107 57 104.4 59.4 100.4 61.3 C 91 66.7 79.2 65.5 74 60 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(74.0f, 60.0f), end = Offset(109.6f, 55.2f))),
                Layer("M 76.9 59.6 C 85.3 57.8 93.9 56.7 103.9 56 C 94.1 58 85.5 59.2 76.9 59.6 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(74.0f, 60.0f), end = Offset(109.6f, 55.2f))),
                Layer("M 74 60 C 71 64.5 62.8 66.8 55.4 64.1 C 52.3 63.2 50.1 61.8 48 60.9 C 50.1 59.8 52.1 58.3 55.2 57.2 C 62.3 54 70.7 55.7 74 60 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(74.0f, 60.0f), end = Offset(48.0f, 60.9f))),
                Layer("M 71.9 60.1 C 65.7 60.8 59.5 61 52.2 60.7 C 59.4 60 65.7 59.8 71.9 60.1 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(74.0f, 60.0f), end = Offset(48.0f, 60.9f))),
                Layer("M66 66 C52 54 38 44 24 40 C19 36 22 26 29 27 C46 30 64 40 80 54 C82 62 74 70 66 66 Z", Brush.linearGradient(0f to Color(0xFF9AD653), 1f to Color(0xFF2F7D2E), start = Offset(40.0f, 30.0f), end = Offset(56.0f, 58.0f))),
            ))
        }
        val Strawberry by lazy {
            Fruit(Color(0xFFF43A5C), listOf(
                Layer("M100 192 C68 180 22 130 22 86 C22 56 48 42 72 47 C84 49 94 53 100 53 C106 53 116 49 128 47 C152 42 178 56 178 86 C178 130 132 180 100 192 Z", Brush.radialGradient(0f to Color(0xFFFF9A9A), 0.4f to Color(0xFFF6365A), 1f to Color(0xFFB00B34), center = Offset(68.0f, 80.0f), radius = 140.0f)),
                Layer("M100 192 C68 180 22 130 22 86 C22 56 48 42 72 47 C84 49 94 53 100 53 C106 53 116 49 128 47 C152 42 178 56 178 86 C178 130 132 180 100 192 Z", Brush.radialGradient(0.66f to Color(0x006A0022), 1f to Color(0x576A0022), center = Offset(100.0f, 104.0f), radius = 104.0f)),
                Layer("M 47.6 83.6 C 47.6 80.4 49.6 77.8 52 77.8 C 54.4 77.8 56.4 80.4 56.4 83.6 C 56.4 86.8 54.4 89.4 52 89.4 C 49.6 89.4 47.6 86.8 47.6 83.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 49.2 82 C 49.2 79.7 50.5 77.8 52 77.8 C 53.5 77.8 54.8 79.7 54.8 82 C 54.8 84.3 53.5 86.2 52 86.2 C 50.5 86.2 49.2 84.3 49.2 82 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 73.6 87.6 C 73.6 84.4 75.6 81.8 78 81.8 C 80.4 81.8 82.4 84.4 82.4 87.6 C 82.4 90.8 80.4 93.4 78 93.4 C 75.6 93.4 73.6 90.8 73.6 87.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 75.2 86 C 75.2 83.7 76.5 81.8 78 81.8 C 79.5 81.8 80.8 83.7 80.8 86 C 80.8 88.3 79.5 90.2 78 90.2 C 76.5 90.2 75.2 88.3 75.2 86 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 101.6 85.6 C 101.6 82.4 103.6 79.8 106 79.8 C 108.4 79.8 110.4 82.4 110.4 85.6 C 110.4 88.8 108.4 91.4 106 91.4 C 103.6 91.4 101.6 88.8 101.6 85.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 103.2 84 C 103.2 81.7 104.5 79.8 106 79.8 C 107.5 79.8 108.8 81.7 108.8 84 C 108.8 86.3 107.5 88.2 106 88.2 C 104.5 88.2 103.2 86.3 103.2 84 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 129.6 87.6 C 129.6 84.4 131.6 81.8 134 81.8 C 136.4 81.8 138.4 84.4 138.4 87.6 C 138.4 90.8 136.4 93.4 134 93.4 C 131.6 93.4 129.6 90.8 129.6 87.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 131.2 86 C 131.2 83.7 132.5 81.8 134 81.8 C 135.5 81.8 136.8 83.7 136.8 86 C 136.8 88.3 135.5 90.2 134 90.2 C 132.5 90.2 131.2 88.3 131.2 86 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 149.6 85.6 C 149.6 82.4 151.6 79.8 154 79.8 C 156.4 79.8 158.4 82.4 158.4 85.6 C 158.4 88.8 156.4 91.4 154 91.4 C 151.6 91.4 149.6 88.8 149.6 85.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 151.2 84 C 151.2 81.7 152.5 79.8 154 79.8 C 155.5 79.8 156.8 81.7 156.8 84 C 156.8 86.3 155.5 88.2 154 88.2 C 152.5 88.2 151.2 86.3 151.2 84 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 39.6 107.6 C 39.6 104.4 41.6 101.8 44 101.8 C 46.4 101.8 48.4 104.4 48.4 107.6 C 48.4 110.8 46.4 113.4 44 113.4 C 41.6 113.4 39.6 110.8 39.6 107.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 41.2 106 C 41.2 103.7 42.5 101.8 44 101.8 C 45.5 101.8 46.8 103.7 46.8 106 C 46.8 108.3 45.5 110.2 44 110.2 C 42.5 110.2 41.2 108.3 41.2 106 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 61.6 113.6 C 61.6 110.4 63.6 107.8 66 107.8 C 68.4 107.8 70.4 110.4 70.4 113.6 C 70.4 116.8 68.4 119.4 66 119.4 C 63.6 119.4 61.6 116.8 61.6 113.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 63.2 112 C 63.2 109.7 64.5 107.8 66 107.8 C 67.5 107.8 68.8 109.7 68.8 112 C 68.8 114.3 67.5 116.2 66 116.2 C 64.5 116.2 63.2 114.3 63.2 112 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 88.6 111.6 C 88.6 108.4 90.6 105.8 93 105.8 C 95.4 105.8 97.4 108.4 97.4 111.6 C 97.4 114.8 95.4 117.4 93 117.4 C 90.6 117.4 88.6 114.8 88.6 111.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 90.2 110 C 90.2 107.7 91.5 105.8 93 105.8 C 94.5 105.8 95.8 107.7 95.8 110 C 95.8 112.3 94.5 114.2 93 114.2 C 91.5 114.2 90.2 112.3 90.2 110 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 116.6 113.6 C 116.6 110.4 118.6 107.8 121 107.8 C 123.4 107.8 125.4 110.4 125.4 113.6 C 125.4 116.8 123.4 119.4 121 119.4 C 118.6 119.4 116.6 116.8 116.6 113.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 118.2 112 C 118.2 109.7 119.5 107.8 121 107.8 C 122.5 107.8 123.8 109.7 123.8 112 C 123.8 114.3 122.5 116.2 121 116.2 C 119.5 116.2 118.2 114.3 118.2 112 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 143.6 109.6 C 143.6 106.4 145.6 103.8 148 103.8 C 150.4 103.8 152.4 106.4 152.4 109.6 C 152.4 112.8 150.4 115.4 148 115.4 C 145.6 115.4 143.6 112.8 143.6 109.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 145.2 108 C 145.2 105.7 146.5 103.8 148 103.8 C 149.5 103.8 150.8 105.7 150.8 108 C 150.8 110.3 149.5 112.2 148 112.2 C 146.5 112.2 145.2 110.3 145.2 108 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 53.6 135.6 C 53.6 132.4 55.6 129.8 58 129.8 C 60.4 129.8 62.4 132.4 62.4 135.6 C 62.4 138.8 60.4 141.4 58 141.4 C 55.6 141.4 53.6 138.8 53.6 135.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 55.2 134 C 55.2 131.7 56.5 129.8 58 129.8 C 59.5 129.8 60.8 131.7 60.8 134 C 60.8 136.3 59.5 138.2 58 138.2 C 56.5 138.2 55.2 136.3 55.2 134 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 76.6 139.6 C 76.6 136.4 78.6 133.8 81 133.8 C 83.4 133.8 85.4 136.4 85.4 139.6 C 85.4 142.8 83.4 145.4 81 145.4 C 78.6 145.4 76.6 142.8 76.6 139.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 78.2 138 C 78.2 135.7 79.5 133.8 81 133.8 C 82.5 133.8 83.8 135.7 83.8 138 C 83.8 140.3 82.5 142.2 81 142.2 C 79.5 142.2 78.2 140.3 78.2 138 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 102.6 139.6 C 102.6 136.4 104.6 133.8 107 133.8 C 109.4 133.8 111.4 136.4 111.4 139.6 C 111.4 142.8 109.4 145.4 107 145.4 C 104.6 145.4 102.6 142.8 102.6 139.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 104.2 138 C 104.2 135.7 105.5 133.8 107 133.8 C 108.5 133.8 109.8 135.7 109.8 138 C 109.8 140.3 108.5 142.2 107 142.2 C 105.5 142.2 104.2 140.3 104.2 138 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 128.6 135.6 C 128.6 132.4 130.6 129.8 133 129.8 C 135.4 129.8 137.4 132.4 137.4 135.6 C 137.4 138.8 135.4 141.4 133 141.4 C 130.6 141.4 128.6 138.8 128.6 135.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 130.2 134 C 130.2 131.7 131.5 129.8 133 129.8 C 134.5 129.8 135.8 131.7 135.8 134 C 135.8 136.3 134.5 138.2 133 138.2 C 131.5 138.2 130.2 136.3 130.2 134 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 69.6 161.6 C 69.6 158.4 71.6 155.8 74 155.8 C 76.4 155.8 78.4 158.4 78.4 161.6 C 78.4 164.8 76.4 167.4 74 167.4 C 71.6 167.4 69.6 164.8 69.6 161.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 71.2 160 C 71.2 157.7 72.5 155.8 74 155.8 C 75.5 155.8 76.8 157.7 76.8 160 C 76.8 162.3 75.5 164.2 74 164.2 C 72.5 164.2 71.2 162.3 71.2 160 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 93.6 165.6 C 93.6 162.4 95.6 159.8 98 159.8 C 100.4 159.8 102.4 162.4 102.4 165.6 C 102.4 168.8 100.4 171.4 98 171.4 C 95.6 171.4 93.6 168.8 93.6 165.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 95.2 164 C 95.2 161.7 96.5 159.8 98 159.8 C 99.5 159.8 100.8 161.7 100.8 164 C 100.8 166.3 99.5 168.2 98 168.2 C 96.5 168.2 95.2 166.3 95.2 164 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M 115.6 159.6 C 115.6 156.4 117.6 153.8 120 153.8 C 122.4 153.8 124.4 156.4 124.4 159.6 C 124.4 162.8 122.4 165.4 120 165.4 C 117.6 165.4 115.6 162.8 115.6 159.6 Z", SolidColor(Color(0x738E0628))),
                Layer("M 117.2 158 C 117.2 155.7 118.5 153.8 120 153.8 C 121.5 153.8 122.8 155.7 122.8 158 C 122.8 160.3 121.5 162.2 120 162.2 C 118.5 162.2 117.2 160.3 117.2 158 Z", SolidColor(Color(0xFFFFE59A))),
                Layer("M100 192 C68 180 22 130 22 86 C22 56 48 42 72 47 C84 49 94 53 100 53 C106 53 116 49 128 47 C152 42 178 56 178 86 C178 130 132 180 100 192 Z", Brush.radialGradient(0f to Color(0x61FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(126.0f, 172.0f), radius = 50.0f)),
                Layer("M100 192 C68 180 22 130 22 86 C22 56 48 42 72 47 C84 49 94 53 100 53 C106 53 116 49 128 47 C152 42 178 56 178 86 C178 130 132 180 100 192 Z", Brush.radialGradient(0f to Color(0xB8FFFFFF), 1f to Color(0x00FFFFFF), center = Offset(56.0f, 78.0f), radius = 36.0f)),
                Layer("M 100 52 C 106.9 46.8 123.2 45.4 136.5 50 C 142.3 51.6 146 53.7 149.7 55.2 C 145.5 56.2 141.2 57.8 135.1 58.6 C 120.5 61.4 105 57.9 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(149.7f, 55.2f))),
                Layer("M 104 52.3 C 116 52.4 128 53.2 141.8 54.7 C 127.7 54.4 115.8 53.7 104 52.3 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(149.7f, 55.2f))),
                Layer("M 100 52 C 95 57.9 79.5 61.4 64.9 58.6 C 58.8 57.8 54.5 56.2 50.3 55.2 C 54 53.7 57.7 51.6 63.5 50 C 76.8 45.4 93.1 46.8 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(50.3f, 55.2f))),
                Layer("M 96 52.3 C 84.2 53.7 72.3 54.4 58.2 54.7 C 72 53.2 84 52.4 96 52.3 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(50.3f, 55.2f))),
                Layer("M 100 52 C 109.8 50.9 122.7 55.9 127.6 64 C 130.2 67.3 130.7 70.1 132 72.5 C 128.1 71.7 123.5 71.2 118.4 69.5 C 105.5 66.2 97.9 58 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(132.0f, 72.5f))),
                Layer("M 102.6 53.6 C 110.9 58.2 118.6 63.1 126.8 69.2 C 117.2 63.9 109.6 59 102.6 53.6 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(132.0f, 72.5f))),
                Layer("M 100 52 C 102.1 58 94.5 66.2 81.6 69.5 C 76.5 71.2 71.9 71.7 68 72.5 C 69.3 70.1 69.8 67.3 72.4 64 C 77.3 55.9 90.2 50.9 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(68.0f, 72.5f))),
                Layer("M 97.4 53.6 C 90.4 59 82.8 63.9 73.2 69.2 C 81.4 63.1 89.1 58.2 97.4 53.6 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(68.0f, 72.5f))),
                Layer("M 100 52 C 107.2 55 110.4 62.9 105.6 69.9 C 104 72.8 101.6 74.8 100 76.8 C 98.4 74.8 96 72.8 94.4 69.9 C 89.6 62.9 92.8 55 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(100.0f, 76.8f))),
                Layer("M 100 54 C 100.8 59.9 100.8 65.9 100 72.8 C 99.2 65.9 99.2 59.9 100 54 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(100.0f, 76.8f))),
                Layer("M 100 52 C 97.6 49 99.9 44.1 106 41.3 C 108.3 39.9 110.6 39.3 112.5 38.6 C 112.4 40 112.7 41.5 112 43.4 C 111.1 48.1 105.4 51.8 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(112.5f, 38.6f))),
                Layer("M 101 50.9 C 103.6 47.5 106.6 44.3 110.5 40.7 C 107.4 44.6 104.4 47.9 101 50.9 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(112.5f, 38.6f))),
                Layer("M 100 52 C 94.6 52 88.5 48.6 87 44 C 86.2 42.1 86.3 40.5 86 39.1 C 88 39.8 90.3 40.3 92.8 41.5 C 99.2 44.1 102.1 48.9 100 52 Z", Brush.linearGradient(0f to Color(0xFF23702B), 0.45f to Color(0xFF3E9A35), 1f to Color(0xFFA6E05A), start = Offset(100.0f, 52.0f), end = Offset(86.0f, 39.1f))),
                Layer("M 98.9 51 C 95.1 48.1 91.8 45 88.3 41.2 C 92.6 44.6 95.9 47.7 98.9 51 Z", Brush.linearGradient(0f to Color(0x0DE9FFC0), 0.5f to Color(0x8CE9FFC0), 1f to Color(0x1AE9FFC0), start = Offset(100.0f, 52.0f), end = Offset(86.0f, 39.1f))),
                Layer("M95 52 C95 40 96 30 90 18 C92 13 100 13 102 17 C106 30 105 42 105 52 C102 55 98 55 95 52 Z", Brush.linearGradient(0f to Color(0xFF9AD653), 1f to Color(0xFF2F7D2E), start = Offset(92.0f, 30.0f), end = Offset(106.0f, 32.0f))),
            ))
        }
    }
}
