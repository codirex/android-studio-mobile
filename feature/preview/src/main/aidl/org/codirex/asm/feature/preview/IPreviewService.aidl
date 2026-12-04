package org.codirex.asm.feature.preview;

import android.os.Bundle;

/** The preview process as the UI process sees it (ADR-0040). */
interface IPreviewService {
    /**
     * Inflates a layout of a built project with its own resources, classes and theme, draws it to
     * a PNG and reports where its views are. The keys of the two bundles are in PreviewProtocol.
     */
    Bundle render(in Bundle request);

    /** Ends the process: used when a view of the project hangs it. */
    oneway void quit();
}
