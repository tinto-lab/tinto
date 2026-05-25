package tinto.dev

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import io.smallrye.jwt.build.Jwt
import java.awt.image.BufferedImage
import java.io.File
import java.security.KeyFactory
import java.security.spec.PKCS8EncodedKeySpec
import java.time.Duration
import java.util.Base64
import javax.imageio.ImageIO

fun main() {
    val projectDir = System.getProperty("projectDir") ?: "."
    val keyFile = File("$projectDir/src/main/resources/privateKey.pem")

    require(keyFile.exists()) {
        "privateKey.pem not found at ${keyFile.absolutePath}"
    }

    val pem = keyFile.readText()
        .replace("-----BEGIN PRIVATE KEY-----", "")
        .replace("-----END PRIVATE KEY-----", "")
        .replace(Regex("\\s"), "")
    val privateKey = KeyFactory.getInstance("RSA")
        .generatePrivate(PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)))

    val token = Jwt.issuer("tinto")
        .subject("cafe_abc123")
        .claim("cafeName", "Test Cafe")
        .claim("cafeId", "cafe_abc123")
        .expiresIn(Duration.ofMinutes(10))
        .sign(privateKey)

    val writer = QRCodeWriter()
    val hints = mapOf(EncodeHintType.MARGIN to 2)
    val bitMatrix = writer.encode(token, BarcodeFormat.QR_CODE, 512, 512, hints)

    val image = BufferedImage(512, 512, BufferedImage.TYPE_INT_RGB)
    for (x in 0 until 512) {
        for (y in 0 until 512) {
            image.setRGB(x, y, if (bitMatrix[x, y]) 0x000000 else 0xFFFFFF)
        }
    }

    val outputFile = File("$projectDir/qr-checkin.png")
    ImageIO.write(image, "PNG", outputFile)
    println("Saved: ${outputFile.absolutePath}")
    println("JWT:   $token")
}
