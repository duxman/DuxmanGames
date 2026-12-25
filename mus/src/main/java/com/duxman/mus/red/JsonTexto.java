package com.duxman.mus.red;

/** Escribe un texto con comillas para meterlo en un mensaje. */
final class JsonTexto {
    private JsonTexto() {
    }

    static String de(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            if (c == '"' || c == '\\') {
                b.append('\\').append(c);
            } else if (c < ' ') {
                b.append(' ');
            } else {
                b.append(c);
            }
        }
        return b.append('"').toString();
    }
}
