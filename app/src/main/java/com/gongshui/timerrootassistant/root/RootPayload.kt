package com.gongshui.timerrootassistant.root

/**
 * The parts of the deployment that do not change from build to build.
 *
 * The payload itself lives in [GsPayloadCatalogue]: every build of the chain
 * carries its own file, its own kernel profile and its own command line.
 */
object RootPayload {

    /** Directory the payload is deployed to. It is world readable by design. */
    const val REMOTE_DIR = "/data/local/tmp"

    /** The kernel profile the in-house line reads. */
    const val CONF_NAME = "timer.conf"

    const val BOOTSTRAP_NAME = "gsroot_bootstrap.sh"
    const val BOOTSTRAP_ASSET = "payload/gsroot_bootstrap.sh"

    /** Handshake version the in-house line expects from the app. */
    const val APP_PROTOCOL = 3

    /** The only kernel line the shipped profile was derived from. */
    const val TARGET_KERNEL = "6.1.172-android14-11-maybe-dirty"

    /** Device identifiers that belong to the targeted tablet. */
    val TARGET_MODELS = listOf("iPA2453", "DPD2345", "iQOO Pad2")

    /** Log file the exploit writes on the device. */
    const val REMOTE_LOG = "$REMOTE_DIR/timer_last.log"

    /** Proof file written by the root shell. */
    const val REMOTE_PROOF = "$REMOTE_DIR/root_proof.txt"

    /** Step file written by the exploit child. */
    const val REMOTE_STEP = "$REMOTE_DIR/child_step.txt"

    /** Persistent root command channel created by the bootstrap script. */
    const val CHANNEL_DIR = "$REMOTE_DIR/rootsh"
    const val CHANNEL_IN = "$CHANNEL_DIR/in"
    const val CHANNEL_OUT = "$CHANNEL_DIR/out"

    const val BINARY_MODE = "755"
    const val TEXT_MODE = "644"
}