package tungnn.tutor.java.foundation.net;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.net.ServerSocket;
import java.net.Socket;
import org.junit.jupiter.api.Test;

class SocketUtilsTest {

    @Test
    void exchangesBytesOverLoopback() throws Exception {
        try (ServerSocket server = SocketUtils.createTcpServerOnFreePort();
                Socket client = SocketUtils.createConnectedTcpSocket("127.0.0.1", server.getLocalPort(), 1000);
                Socket accepted = server.accept()) {

            SocketUtils.sendTcpBytes(client, new byte[] {1, 2, 3});
            var buffer = new byte[3];

            assertThat(SocketUtils.receiveTcpBytesFully(accepted, buffer)).isEqualTo(3);
            assertThat(buffer).containsExactly(1, 2, 3);
        }
    }

    @Test
    void detectsOpenAndClosedPorts() throws Exception {
        int closedPort;
        try (ServerSocket server = SocketUtils.createTcpServerOnFreePort()) {
            assertThat(SocketUtils.isTcpPortOpen("127.0.0.1", server.getLocalPort(), 1000))
                    .isTrue();
            closedPort = server.getLocalPort();
        }

        assertThat(SocketUtils.isTcpPortOpen("127.0.0.1", closedPort, 500)).isFalse();
    }

    @Test
    void failedConnectReportsHostAndPort() throws Exception {
        int port;
        try (ServerSocket server = SocketUtils.createTcpServerOnFreePort()) {
            port = server.getLocalPort();
        }

        assertThatThrownBy(() -> SocketUtils.createConnectedTcpSocket("127.0.0.1", port, 500))
                .isInstanceOf(UncheckedIOException.class)
                .hasMessageContaining("127.0.0.1:" + port);
    }

    @Test
    void bindFailureOnTakenPortThrows() throws Exception {
        try (ServerSocket first = new ServerSocket(0)) {
            assertThatThrownBy(() -> SocketUtils.createTcpServer(first.getLocalPort(), 5))
                    .isInstanceOf(UncheckedIOException.class);
        }
    }

    @Test
    void validatesPortsAndTimeouts() {
        assertThatThrownBy(() -> SocketUtils.createTcpServer(70000, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocketUtils.createUdpSocket(-1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocketUtils.isTcpPortOpen("localhost", 80, -1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocketUtils.createUdpReceivePacket(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SocketUtils.createConnectedTcpSocket(null, 80, 1))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void sendsUdpDatagram() throws Exception {
        try (var receiver = SocketUtils.createUdpSocketOnEphemeralPort();
                var sender = SocketUtils.createUdpSocketOnEphemeralPort()) {
            var loopback = java.net.InetAddress.getLoopbackAddress();

            SocketUtils.sendUdpBytes(sender, new byte[] {9}, loopback, receiver.getLocalPort());
            var packet = SocketUtils.createUdpReceivePacket(8);
            receiver.setSoTimeout(1000);

            assertThat(SocketUtils.receiveUdpBytes(receiver, packet)).isEqualTo(1);
            assertThat(packet.getData()[0]).isEqualTo((byte) 9);
        }
    }
}
