package tungnn.tutor.java.foundation.net;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketException;
import java.net.UnknownHostException;
import java.util.Objects;
import tungnn.tutor.java.foundation.io.IoStreamUtils;

public final class SocketUtils {

    private SocketUtils() {
        // Prevent instantiation
    }

    // ==========================================
    // FACTORY UTILS (TCP & UDP)
    // ==========================================

    public static Socket createConnectedTcpSocket(String host, int port, int connectTimeoutMs) {
        Objects.requireNonNull(host, "host must not be null");
        requirePort(port);
        requireNonNegative(connectTimeoutMs, "connectTimeoutMs");
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(host, port), connectTimeoutMs);
            return socket;
        } catch (IOException e) {
            IoStreamUtils.closeQuietly(socket);
            throw new UncheckedIOException(String.format("Failed to connect TCP socket to %s:%d", host, port), e);
        }
    }

    public static ServerSocket createTcpServer(int port, int backlog) {
        requirePort(port);
        ServerSocket serverSocket = null;
        try {
            serverSocket = new ServerSocket();
            serverSocket.setReuseAddress(true);
            serverSocket.bind(new InetSocketAddress(port), backlog);
            return serverSocket;
        } catch (IOException e) {
            IoStreamUtils.closeQuietly(serverSocket);
            throw new UncheckedIOException(String.format("Failed to bind TCP ServerSocket on port %d", port), e);
        }
    }

    public static ServerSocket createTcpServerOnFreePort() {
        return createTcpServer(0, 50);
    }

    public static DatagramSocket createUdpSocket(int port) {
        requirePort(port);
        DatagramSocket socket = null;
        try {
            socket = new DatagramSocket(null);
            socket.setReuseAddress(true);
            socket.bind(new InetSocketAddress(port));
            return socket;
        } catch (SocketException e) {
            IoStreamUtils.closeQuietly(socket);
            throw new UncheckedIOException(String.format("Failed to create UDP socket on port %d", port), e);
        }
    }

    public static DatagramSocket createUdpSocketOnEphemeralPort() {
        // Port 0 tells the OS to automatically assign an available ephemeral port.
        return createUdpSocket(0);
    }

    public static DatagramPacket createUdpReceivePacket(int bufferSize) {
        if (bufferSize <= 0) {
            throw new IllegalArgumentException("bufferSize must be greater than 0");
        }
        byte[] buffer = new byte[bufferSize];
        return new DatagramPacket(buffer, buffer.length);
    }

    public static DatagramPacket createUdpSendPacket(byte[] data, String host, int port) {
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(host, "host must not be null");
        requirePort(port);
        try {
            InetAddress address = InetAddress.getByName(host);
            return new DatagramPacket(data, data.length, address, port);
        } catch (UnknownHostException e) {
            throw new UncheckedIOException(String.format("Failed to resolve host address for %s", host), e);
        }
    }

    // ==========================================
    // TCP UTILS
    // ==========================================

    public static void sendTcpBytes(Socket socket, byte[] data) {
        Objects.requireNonNull(socket, "socket must not be null");
        Objects.requireNonNull(data, "data must not be null");
        try {
            OutputStream out = socket.getOutputStream();
            out.write(data);
            out.flush();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to write data to TCP socket", e);
        }
    }

    public static int receiveTcpBytes(Socket socket, byte[] buffer) {
        Objects.requireNonNull(socket, "socket must not be null");
        Objects.requireNonNull(buffer, "buffer must not be null");
        try {
            InputStream in = socket.getInputStream();
            return in.read(buffer);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read data from TCP socket", e);
        }
    }

    public static int receiveTcpBytesFully(Socket socket, byte[] buffer) {
        Objects.requireNonNull(socket, "socket must not be null");
        Objects.requireNonNull(buffer, "buffer must not be null");
        try {
            InputStream in = socket.getInputStream();
            return in.readNBytes(buffer, 0, buffer.length);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read complete data frame from TCP socket", e);
        }
    }

    public static boolean isTcpPortOpen(String host, int port, int timeoutMs) {
        Objects.requireNonNull(host, "host must not be null");
        requirePort(port);
        requireNonNegative(timeoutMs, "timeoutMs");
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), timeoutMs);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static int findFreeTcpPort() {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to find an available TCP port", e);
        }
    }

    // ==========================================
    // UDP UTILS
    // ==========================================

    public static void sendUdpBytes(DatagramSocket socket, byte[] data, InetAddress address, int port) {
        Objects.requireNonNull(socket, "socket must not be null");
        Objects.requireNonNull(data, "data must not be null");
        Objects.requireNonNull(address, "address must not be null");
        requirePort(port);
        try {
            DatagramPacket packet = new DatagramPacket(data, data.length, address, port);
            socket.send(packet);
        } catch (IOException e) {
            throw new UncheckedIOException(
                    String.format("Failed to send UDP packet to %s:%d", address.getHostAddress(), port), e);
        }
    }

    public static int receiveUdpBytes(DatagramSocket socket, DatagramPacket packet) {
        Objects.requireNonNull(socket, "socket must not be null");
        Objects.requireNonNull(packet, "packet must not be null");
        try {
            socket.receive(packet);
            return packet.getLength();
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to receive UDP packet", e);
        }
    }

    // ==========================================
    // SOCKET MANAGEMENT UTILS
    // ==========================================

    public static void closeQuietly(AutoCloseable closeable) {
        if (closeable != null) {
            try {
                closeable.close();
            } catch (Exception ignored) {
                // Ignore exception during cleanup
            }
        }
    }

    private static void requirePort(int port) {
        if (port < 0 || port > 65535) {
            throw new IllegalArgumentException("port must be between 0 and 65535: " + port);
        }
    }

    private static void requireNonNegative(int value, String name) {
        if (value < 0) {
            throw new IllegalArgumentException(name + " must not be negative: " + value);
        }
    }
}
