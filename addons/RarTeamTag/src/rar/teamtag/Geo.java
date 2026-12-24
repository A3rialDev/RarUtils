package rar.teamtag;

import java.io.BufferedReader;
import java.io.IOException;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Country of an address from the DB-IP "IP to Country Lite" CSV (CC BY 4.0, db-ip.com).
 * Looked up on this machine; no address is sent anywhere. IPv6 is matched on its first 64 bits.
 */
final class Geo {
    private record Table(long[] starts, String[] codes) {
        String find(long key) {
            int at = Arrays.binarySearch(starts, key);
            if (at < 0) at = -at - 2;
            return at < 0 ? "" : codes[at];
        }
    }

    private final Table four;
    private final Table six;

    private Geo(Table four, Table six) {
        this.four = four;
        this.six = six;
    }

    /** Rows are "first,last,code", sorted and without gaps, so only the first address is kept. */
    static Geo load(Path csv) throws IOException {
        List<long[]> starts4 = new ArrayList<>(), starts6 = new ArrayList<>();
        List<String> codes4 = new ArrayList<>(), codes6 = new ArrayList<>();
        try (BufferedReader in = Files.newBufferedReader(csv, StandardCharsets.US_ASCII)) {
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] part = line.split(",");
                if (part.length != 3) continue;
                String code = part[2].equals("ZZ") ? "" : part[2].intern();
                // literal addresses only, so this never does a DNS lookup
                InetAddress first = InetAddress.getByName(part[0]);
                boolean v6 = first.getAddress().length == 16;
                (v6 ? starts6 : starts4).add(new long[] {key(first)});
                (v6 ? codes6 : codes4).add(code);
            }
        }
        return new Geo(table(starts4, codes4), table(starts6, codes6));
    }

    private static Table table(List<long[]> starts, List<String> codes) {
        long[] keys = new long[starts.size()];
        for (int i = 0; i < keys.length; i++) keys[i] = starts.get(i)[0];
        return new Table(keys, codes.toArray(String[]::new));
    }

    /** A number that sorts like the address. */
    private static long key(InetAddress address) {
        byte[] bytes = address.getAddress();
        if (bytes.length == 4) return ByteBuffer.wrap(bytes).getInt() & 0xFFFFFFFFL;
        return ByteBuffer.wrap(bytes).getLong() ^ Long.MIN_VALUE; // unsigned order in a signed long
    }

    /** Two capital letters, or "" for private and unknown addresses. */
    String country(InetAddress address) {
        if (address.isLoopbackAddress() || address.isSiteLocalAddress()) return "";
        return (address.getAddress().length == 4 ? four : six).find(key(address));
    }
}
