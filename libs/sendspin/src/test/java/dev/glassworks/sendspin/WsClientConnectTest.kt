package dev.glassworks.sendspin

import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test
import java.io.IOException
import java.net.InetAddress
import java.net.Socket
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocketFactory

/** [WsClient.connect] fails with an [IOException] only, whatever goes wrong before the upgrade. */
class WsClientConnectTest {
    @Test fun aPortOutOfRangeIsAnIoException() {
        try { WsClient.connect("ws://127.0.0.1:65536/"); fail() } catch (_: IOException) {}
    }

    @Test fun anOpenerThatThrowsSomethingElseIsAnIoException() {
        val opener: (String, Int, Int) -> Socket = { _, _, _ -> throw IllegalStateException("no network") }
        try { WsClient.connect("ws://127.0.0.1:1/", 1_000, 1_000, opener); fail() } catch (_: IOException) {}
    }

    @Test fun usesConfiguredHttpsSocketFactory() {
        val original = HttpsURLConnection.getDefaultSSLSocketFactory()
        val configuredFailure = IOException("configured HTTPS socket factory")
        val factory = object : SSLSocketFactory() {
            override fun getDefaultCipherSuites() = original.defaultCipherSuites
            override fun getSupportedCipherSuites() = original.supportedCipherSuites
            override fun createSocket(socket: Socket, host: String, port: Int, autoClose: Boolean): Socket =
                throw configuredFailure
            override fun createSocket(host: String, port: Int) = error("unexpected overload")
            override fun createSocket(host: String, port: Int, address: InetAddress, localPort: Int) =
                error("unexpected overload")
            override fun createSocket(address: InetAddress, port: Int) = error("unexpected overload")
            override fun createSocket(address: InetAddress, port: Int, localAddress: InetAddress, localPort: Int) =
                error("unexpected overload")
        }
        val opener: (String, Int, Int) -> Socket = { _, _, _ ->
            object : Socket() {
                override fun setTcpNoDelay(on: Boolean) {}
            }
        }

        HttpsURLConnection.setDefaultSSLSocketFactory(factory)
        try {
            WsClient.connect("wss://localhost/", 1_000, 1_000, opener)
            fail("Expected the configured HTTPS socket factory to throw")
        } catch (error: IOException) {
            assertSame(configuredFailure, error)
        } finally {
            HttpsURLConnection.setDefaultSSLSocketFactory(original)
        }
    }
}
