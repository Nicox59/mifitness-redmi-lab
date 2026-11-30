package cl.niar.esferasredmi;

import java.io.IOException;

final class LinternaFace {
    static final int ID = 10934;
    static final String FILE_NAME = "Linterna-Verde.face";
    static final String MIME_TYPE = "application/octet-stream";

    private LinternaFace() {}

    static FaceFile parse(byte[] bytes) throws IOException {
        FaceFile face = FaceFile.parse(bytes);
        if (face.id != ID || face.entries != 48) {
            throw new IOException("No se pudo verificar la copia incluida de Linterna Verde.");
        }
        return face;
    }
}
