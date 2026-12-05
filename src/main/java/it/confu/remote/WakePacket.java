package it.confu.remote;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

/** Pure Java, independently tested without an Android runtime. */
final class WakePacket {
    static final String DEFAULT_BROADCAST = "255.255.255.255";
    static final int PORT = 9;
    private static final Pattern MAC = Pattern.compile(
        "(?:[0-9a-f]{12}|[0-9a-f]{2}([:-])(?:[0-9a-f]{2}\\1){4}[0-9a-f]{2})",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern OCTET = Pattern.compile("[0-9]{1,3}");

    private WakePacket() { }

    static byte[] macBytes(String input) {
        final String value = input == null ? "" : input.trim();
        if (!MAC.matcher(value).matches()) {
            throw new IllegalArgumentException("Inserisci un indirizzo MAC, ad esempio 00:11:22:33:44:55.");
        }
        final String digits = value.replace(":", "").replace("-", "");
        final byte[] bytes = new byte[6];
        boolean nonzero = false;
        for (int i = 0; i < bytes.length; i++) {
            bytes[i] = (byte) Integer.parseInt(digits.substring(i * 2, i * 2 + 2), 16);
            nonzero |= (bytes[i] != 0);
        }
        if (!nonzero || (bytes[0] & 1) != 0) {
            throw new IllegalArgumentException("Usa il MAC unicast della scheda di rete Ethernet del PC.");
        }
        return bytes;
    }

    static String normalizedMac(String input) {
        byte[] bytes = macBytes(input);
        final StringBuilder output = new StringBuilder(17);
        for (byte b : bytes) {
            if (output.length() != 0) output.append(':');
            output.append(String.format(Locale.ROOT, "%02X", b & 255));
        }
        return output.toString();
    }

    static byte[] create(String mac) {
        final byte[] address = macBytes(mac);
        final byte[] payload = new byte[102];
        Arrays.fill(payload, 0, 6, (byte) 0xff);
        for (int i = 0; i < 16; i++) System.arraycopy(address, 0, payload, 6 + i * 6, 6);
        return payload;
    }

    static String normalizedBroadcast(String input) {
        final Inet4Address address = ipv4(input);
        return address.getHostAddress();
    }

    static Inet4Address ipv4(String input) {
        String value = input == null ? "" : input.trim();
        if (value.isEmpty()) value = DEFAULT_BROADCAST;
        final String[] parts = value.split("\\.", -1);
        final byte[] bytes = new byte[4];
        if (parts.length != bytes.length) throw invalidBroadcast();
        for (int i = 0; i < bytes.length; i++) {
            if (!OCTET.matcher(parts[i]).matches()) throw invalidBroadcast();
            final int part = Integer.parseInt(parts[i]);
            if (part > 255) throw invalidBroadcast();
            bytes[i] = (byte) part;
        }
        try {
            return (Inet4Address) InetAddress.getByAddress(bytes);
        } catch (UnknownHostException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static IllegalArgumentException invalidBroadcast() {
        return new IllegalArgumentException("Il broadcast deve essere un indirizzo IPv4, oppure lascia il campo vuoto.");
    }

    static boolean permittedBroadcast(Inet4Address target, InetAddress local, int prefix) {
        if (DEFAULT_BROADCAST.equals(target.getHostAddress())) return true;
        if (!(local instanceof Inet4Address) || prefix < 1 || prefix > 30) return false;
        final int hostBits = (int) ((1L << (32 - prefix)) - 1L);
        return asInt(target) == (asInt(local) | hostBits);
    }

    private static int asInt(InetAddress address) {
        final byte[] bytes = address.getAddress();
        return ((bytes[0] & 255) << 24) | ((bytes[1] & 255) << 16)
            | ((bytes[2] & 255) << 8) | (bytes[3] & 255);
    }
}
