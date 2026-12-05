package it.confu.remote;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.Arrays;

public final class WakePacketTest {
    private static void must(boolean condition) {
        if (!condition) throw new AssertionError();
    }
    private static void rejects(Runnable callback) {
        try {
            callback.run();
        } catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Expected rejecting invalid value");
    }
    public static void main(String[] args) throws Exception {
        byte[] expected = { 0x02, 0x22, 0x33, 0x44, 0x55, (byte) 0xf6 };
        byte[] packet = WakePacket.create("02:22:33:44:55:F6");
        must(packet.length == 102 && WakePacket.PORT == 9);
        for (int i = 0; i < 6; i++) must((packet[i] & 255) == 255);
        for (int i = 6; i < packet.length; i++) must(packet[i] == expected[(i - 6) % 6]);
        must("02:22:33:44:55:F6".equals(WakePacket.normalizedMac("02-22-33-44-55-f6")));
        must("02:22:33:44:55:F6".equals(WakePacket.normalizedMac("0222334455f6")));
        rejects(() -> WakePacket.create("01:22:33:44:55:F6"));
        rejects(() -> WakePacket.create("00:00:00:00:00:00"));
        rejects(() -> WakePacket.create("02:22-33:44:55:F6"));
        rejects(() -> WakePacket.ipv4("192.168.1.256"));
        rejects(() -> WakePacket.ipv4("224.0.1"));
        rejects(() -> WakePacket.ipv4("example.org"));
        must("255.255.255.255".equals(WakePacket.normalizedBroadcast("")));
        must(WakePacket.permittedBroadcast(WakePacket.ipv4("192.168.2.255"), WakePacket.ipv4("192.168.2.5"), 24));
        must(WakePacket.permittedBroadcast(WakePacket.ipv4("192.168.2.127"), WakePacket.ipv4("192.168.2.5"), 25));
        must(!WakePacket.permittedBroadcast(WakePacket.ipv4("192.168.2.255"), WakePacket.ipv4("192.168.2.5"), 25));
        must(!WakePacket.permittedBroadcast(WakePacket.ipv4("8.8.8.8"), WakePacket.ipv4("192.168.2.5"), 24));
        must(!WakePacket.permittedBroadcast(WakePacket.ipv4("192.168.2.5"), WakePacket.ipv4("192.168.2.5"), 32));
        InetAddress loopback = InetAddress.getByName("127.0.0.1");
        try (DatagramSocket receiver = new DatagramSocket(0, loopback);
             DatagramSocket sender = new DatagramSocket(0, loopback)) {
            receiver.setSoTimeout(2000);
            sender.send(new DatagramPacket(packet, packet.length, loopback, receiver.getLocalPort()));
            DatagramPacket incoming = new DatagramPacket(new byte[102], 102);
            receiver.receive(incoming);
            must(incoming.getLength() == 102 && Arrays.equals(incoming.getData(), packet));
        }
        System.out.println("OK: magic packet, MAC input, local broadcast validation, UDP bytes over loopback.");
    }
}
