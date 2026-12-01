package mas;

import arc.util.serialization.Json;
import arc.util.serialization.JsonWriter;

import java.util.UUID;

final class SyncManifest {
    static final int protocol = 1;
    static final int scope = 1;
    static final long maxPayloadSize = 512L * 1024L * 1024L;
    static final String genesis = "GENESIS";

    public int protocolVersion = protocol;
    public int scopeVersion = scope;
    public String producerRole;
    public String producerId;
    public long producerSequence;
    public String generationId;
    public String baseGenerationId;
    public String payloadName;
    public long payloadSize;
    public String sha256;
    public String mindustryBuild;
    public String modVersion;
    public long createdAt;
    // Protocol 2 records the two branches and the player's explicit decision.
    public String decision = "";
    public String otherParent = "";
    public String localParent = "";
    public String localProgress = "";
    public String localArchiveHash = "";
    public String peerHash = "";

    String decisionId() {
        String key = producerRole + "|" + producerId + "|" + producerSequence + "|" + baseGenerationId
                + "|" + otherParent + "|" + localParent + "|" + decision + "|" + localProgress + "|" + peerHash
                + "|" + localArchiveHash + "|" + payloadSize + "|" + sha256;
        return UUID.nameUUIDFromBytes(key.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
    }

    String toJson() {
        Json json = new Json();
        json.setOutputType(JsonWriter.OutputType.json);
        return json.prettyPrint(this);
    }

    static SyncManifest fromJson(String value) {
        try {
            SyncManifest manifest = new Json().fromJson(SyncManifest.class, value);
            if (manifest == null) throw new IllegalArgumentException("Empty manifest.");
            return manifest;
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid sync manifest.", e);
        }
    }

    void validate(String expectedRole, String expectedPayload) {
        validateEnvelope(expectedRole, expectedPayload);
        if (scopeVersion != scope) throw new IllegalArgumentException("Unsupported sync scope version.");
        if (protocolVersion == 2) {
            if (!decision.matches("(offer|accept)-(pc|android)") || !SyncCoordinator.supportsDecisionRecords(modVersion)
                    || !localProgress.matches("[0-9a-f]{64}") || !localArchiveHash.matches("[0-9a-f]{64}")
                    || !peerHash.matches("[0-9a-f]{64}")
                    || !decisionId().equals(generationId)) throw new IllegalArgumentException("Invalid conflict record.");
            if (!genesis.equals(otherParent)) requireUuid(otherParent, "second parent");
            if (!genesis.equals(localParent)) requireUuid(localParent, "local parent");
        } else if (protocolVersion != protocol || !decision.isEmpty() || !otherParent.isEmpty() || !localParent.isEmpty()
                || !localProgress.isEmpty() || !localArchiveHash.isEmpty() || !peerHash.isEmpty()) throw new IllegalArgumentException("Unsupported sync protocol.");
        if (!MindustryAutomaticSync.gameVersion().equals(mindustryBuild)) throw new IllegalArgumentException("Mindustry version mismatch.");
    }

    void validateEnvelope(String expectedRole, String expectedPayload) {
        if (!expectedRole.equals(producerRole)) throw new IllegalArgumentException("Unexpected producer role.");
        requireUuid(producerId, "producer ID");
        if (producerSequence <= 0) throw new IllegalArgumentException("Invalid producer sequence.");
        requireUuid(generationId, "generation ID");
        if (!genesis.equals(baseGenerationId)) requireUuid(baseGenerationId, "base generation");
        if (!expectedPayload.equals(payloadName)) throw new IllegalArgumentException("Unexpected payload name.");
        if (payloadSize <= 0 || payloadSize > maxPayloadSize || sha256 == null || !sha256.matches("[0-9a-f]{64}")) {
            throw new IllegalArgumentException("Invalid payload checksum or size.");
        }
    }

    private static void requireUuid(String value, String name) {
        try {
            UUID.fromString(value);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid " + name + ".", e);
        }
    }
}
