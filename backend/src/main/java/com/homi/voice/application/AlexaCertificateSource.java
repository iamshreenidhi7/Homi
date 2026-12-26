package com.homi.voice.application;

import java.io.IOException;
import java.net.URI;

/** Port for downloading Amazon's signing certificates (ARCHITECTURE.md §11.1). */
interface AlexaCertificateSource {

    /** The PEM chain at {@code url}, which the caller has already checked to be Amazon's. */
    byte[] fetch(URI url) throws IOException;
}
