package com.stampd.util;

import java.nio.charset.StandardCharsets;

/**
 * Générateur de QR Code ISO/IEC 18004 (Version 2-L et 3-L, mode Byte, correction Reed-Solomon GF(256))
 * écrit en 100% Java pur sans dépendance externe. Retourne une image vectorielle SVG scannable.
 */
public final class QrCodeGenerator {

    private static final int[] GF_EXP = new int[512];
    private static final int[] GF_LOG = new int[256];

    static {
        int x = 1;
        for (int i = 0; i < 255; i++) {
            GF_EXP[i] = x;
            GF_LOG[x] = i;
            x <<= 1;
            if ((x & 0x100) != 0) {
                x ^= 0x11D; // Polynôme primitif QR : x^8 + x^4 + x^3 + x^2 + 1
            }
        }
        for (int i = 255; i < 512; i++) {
            GF_EXP[i] = GF_EXP[i - 255];
        }
    }

    private QrCodeGenerator() {
    }

    public static String toSvg(String text, int moduleSizePx) {
        boolean[][] matrix = encode(text);
        int size = matrix.length;
        int quietZone = 3;
        int totalModules = size + quietZone * 2;
        int totalPx = totalModules * moduleSizePx;

        StringBuilder svg = new StringBuilder(4096);
        svg.append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 ")
                .append(totalModules).append(" ").append(totalModules)
                .append("\" width=\"").append(totalPx).append("\" height=\"").append(totalPx)
                .append("\" shape-rendering=\"crispEdges\">");
        svg.append("<rect width=\"100%\" height=\"100%\" fill=\"#FFFFFF\"/>");
        svg.append("<path fill=\"#1B1410\" d=\"");
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (matrix[r][c]) {
                    svg.append('M').append(c + quietZone).append(',').append(r + quietZone)
                            .append("h1v1h-1z");
                }
            }
        }
        svg.append("\"/></svg>");
        return svg.toString();
    }

    public static boolean[][] encode(String text) {
        byte[] payload = (text == null ? "" : text).getBytes(StandardCharsets.UTF_8);
        if (payload.length > 53) {
            byte[] trimmed = new byte[53];
            System.arraycopy(payload, 0, trimmed, 0, 53);
            payload = trimmed;
        }

        // Sélection automatique Version 2-L (<= 32 octets) ou Version 3-L (<= 53 octets)
        boolean useV2 = payload.length <= 32;
        int size = useV2 ? 25 : 29;
        int dataCodewordsCount = useV2 ? 34 : 55;
        int ecCodewordsCount = useV2 ? 10 : 15;
        int alignCenter = useV2 ? 18 : 22;

        byte[] data = buildDataCodewords(payload, dataCodewordsCount);
        byte[] ec = computeReedSolomon(data, ecCodewordsCount);

        byte[] allCodewords = new byte[data.length + ec.length];
        System.arraycopy(data, 0, allCodewords, 0, data.length);
        System.arraycopy(ec, 0, allCodewords, data.length, ec.length);

        boolean[][] modules = new boolean[size][size];
        boolean[][] isFunction = new boolean[size][size];

        drawFunctionPatterns(modules, isFunction, size, alignCenter);
        placeDataBits(modules, isFunction, size, allCodewords);

        // Applique le masque 0 : (ligne + colonne) % 2 == 0
        int mask = 0;
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) {
                if (!isFunction[r][c] && ((r + c) % 2 == 0)) {
                    modules[r][c] = !modules[r][c];
                }
            }
        }

        drawFormatInfo(modules, size, mask);
        return modules;
    }

    private static byte[] buildDataCodewords(byte[] payload, int capacityBytes) {
        int totalBits = capacityBytes * 8;
        int[] bits = new int[totalBits];
        int pos = 0;

        // Indicateur mode Byte : 0100
        pos = appendBits(bits, pos, 0b0100, 4);
        // Longueur du texte sur 8 bits
        pos = appendBits(bits, pos, payload.length, 8);
        // Octets UTF-8
        for (byte b : payload) {
            pos = appendBits(bits, pos, b & 0xFF, 8);
        }
        // Terminateur (jusqu'à 4 zéros)
        int termLen = Math.min(4, totalBits - pos);
        pos += termLen;
        // Alignement sur octet
        while (pos % 8 != 0) {
            pos++;
        }

        byte[] out = new byte[capacityBytes];
        int byteIndex = 0;
        for (int i = 0; i < pos; i += 8) {
            int val = 0;
            for (int b = 0; b < 8; b++) {
                val = (val << 1) | bits[i + b];
            }
            out[byteIndex++] = (byte) val;
        }
        // Octets de remplissage standard QR : 0xEC puis 0x11
        boolean toggle = true;
        while (byteIndex < capacityBytes) {
            out[byteIndex++] = (byte) (toggle ? 0xEC : 0x11);
            toggle = !toggle;
        }
        return out;
    }

    private static int appendBits(int[] bits, int pos, int value, int length) {
        for (int i = length - 1; i >= 0; i--) {
            bits[pos++] = (value >> i) & 1;
        }
        return pos;
    }

    private static byte[] computeReedSolomon(byte[] data, int ecCount) {
        int[] gen = new int[ecCount + 1];
        gen[0] = 1;
        for (int i = 0; i < ecCount; i++) {
            int[] next = new int[ecCount + 1];
            int factor = GF_EXP[i];
            for (int j = 0; j <= i; j++) {
                next[j] ^= gen[j];
                next[j + 1] ^= gfMul(gen[j], factor);
            }
            gen = next;
        }

        int[] rem = new int[ecCount];
        for (byte b : data) {
            int factor = (b & 0xFF) ^ rem[0];
            System.arraycopy(rem, 1, rem, 0, ecCount - 1);
            rem[ecCount - 1] = 0;
            for (int j = 0; j < ecCount; j++) {
                rem[j] ^= gfMul(gen[j + 1], factor);
            }
        }

        byte[] ec = new byte[ecCount];
        for (int i = 0; i < ecCount; i++) {
            ec[i] = (byte) rem[i];
        }
        return ec;
    }

    private static int gfMul(int a, int b) {
        if (a == 0 || b == 0) {
            return 0;
        }
        return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    private static void drawFunctionPatterns(boolean[][] modules, boolean[][] isFunction, int size, int alignCenter) {
        // 3 motifs de détection (Finder Patterns) 7x7 + séparateur blanc
        drawFinder(modules, isFunction, 0, 0, size);
        drawFinder(modules, isFunction, 0, size - 7, size);
        drawFinder(modules, isFunction, size - 7, 0, size);

        // Motif d'alignement 5x5
        for (int dr = -2; dr <= 2; dr++) {
            for (int dc = -2; dc <= 2; dc++) {
                int r = alignCenter + dr;
                int c = alignCenter + dc;
                int dist = Math.max(Math.abs(dr), Math.abs(dc));
                modules[r][c] = (dist != 1);
                isFunction[r][c] = true;
            }
        }

        // Motifs de synchronisation (Timing Patterns) ligne 6 et colonne 6
        for (int i = 8; i < size - 8; i++) {
            boolean dark = (i % 2 == 0);
            modules[6][i] = dark;
            isFunction[6][i] = true;
            modules[i][6] = dark;
            isFunction[i][6] = true;
        }

        // Module noir fixe obligatoire
        modules[size - 8][8] = true;
        isFunction[size - 8][8] = true;

        // Réserve les zones d'information de format
        for (int i = 0; i <= 8; i++) {
            if (i != 6) {
                isFunction[8][i] = true;
                isFunction[i][8] = true;
            }
        }
        for (int i = size - 8; i < size; i++) {
            isFunction[8][i] = true;
            isFunction[i][8] = true;
        }
    }

    private static void drawFinder(boolean[][] modules, boolean[][] isFunction, int top, int left, int size) {
        for (int r = -1; r <= 7; r++) {
            for (int c = -1; c <= 7; c++) {
                int rr = top + r;
                int cc = left + c;
                if (rr < 0 || rr >= size || cc < 0 || cc >= size) {
                    continue;
                }
                boolean dark = r >= 0 && r <= 6 && c >= 0 && c <= 6
                        && (r == 0 || r == 6 || c == 0 || c == 6 || (r >= 2 && r <= 4 && c >= 2 && c <= 4));
                modules[rr][cc] = dark;
                isFunction[rr][cc] = true;
            }
        }
    }

    private static void placeDataBits(boolean[][] modules, boolean[][] isFunction, int size, byte[] codewords) {
        int totalBits = codewords.length * 8;
        int bitIdx = 0;
        boolean upward = true;

        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) {
                right = 5; // Saute la colonne de timing 6
            }
            for (int step = 0; step < size; step++) {
                int r = upward ? (size - 1 - step) : step;
                for (int offset = 0; offset < 2; offset++) {
                    int c = right - offset;
                    if (!isFunction[r][c]) {
                        boolean bit = false;
                        if (bitIdx < totalBits) {
                            bit = ((codewords[bitIdx / 8] >> (7 - (bitIdx % 8))) & 1) != 0;
                            bitIdx++;
                        }
                        modules[r][c] = bit;
                    }
                }
            }
            upward = !upward;
        }
    }

    private static void drawFormatInfo(boolean[][] modules, int size, int mask) {
        int data = (0b01 << 3) | mask; // 01 = Niveau correction L
        int rem = data << 10;
        for (int i = 14; i >= 10; i--) {
            if (((rem >> i) & 1) != 0) {
                rem ^= (0x537 << (i - 10));
            }
        }
        int formatBits = ((data << 10) | rem) ^ 0x5412;

        for (int i = 0; i <= 5; i++) {
            modules[8][i] = ((formatBits >> (14 - i)) & 1) != 0;
        }
        modules[8][7] = ((formatBits >> 8) & 1) != 0;
        modules[8][8] = ((formatBits >> 7) & 1) != 0;
        modules[7][8] = ((formatBits >> 6) & 1) != 0;
        for (int i = 9; i < 15; i++) {
            modules[14 - i][8] = ((formatBits >> (14 - i)) & 1) != 0;
        }

        for (int i = 0; i < 7; i++) {
            modules[size - 1 - i][8] = ((formatBits >> (14 - i)) & 1) != 0;
        }
        for (int i = 7; i < 15; i++) {
            modules[8][size - 15 + i] = ((formatBits >> (14 - i)) & 1) != 0;
        }
    }
}
