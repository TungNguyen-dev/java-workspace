package tungnn.tutor.java.ai.config.source;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import tools.jackson.databind.json.JsonMapper;

final class VaultSecretSource {

    static final String ENV_ADDR = "VAULT_ADDR";
    static final String ENV_TOKEN = "VAULT_TOKEN";
    static final String ENV_SECRET_PATH = "VAULT_SECRET_PATH";
    static final String ENV_NAMESPACE = "VAULT_NAMESPACE";
    static final String DEFAULT_SECRET_PATH = "secret/java-workspace";

    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private final String address;
    private final String token;
    private final String secretPath;
    private final String namespace;

    private VaultSecretSource(String address, String token, String secretPath, String namespace) {
        this.address = address;
        this.token = token;
        this.secretPath = secretPath;
        this.namespace = namespace;
    }

    static VaultSecretSource fromEnvironment(UnaryOperator<String> environment) {
        var address = blankToNull(environment.apply(ENV_ADDR));
        if (address == null) {
            return null;
        }
        var path = blankToNull(environment.apply(ENV_SECRET_PATH));
        return new VaultSecretSource(
                address.replaceAll("/+$", ""),
                blankToNull(environment.apply(ENV_TOKEN)),
                path == null ? DEFAULT_SECRET_PATH : path.replaceAll("^/+|/+$", ""),
                blankToNull(environment.apply(ENV_NAMESPACE)));
    }

    String address() {
        return address;
    }

    Fetched fetch() {
        if (token == null) {
            return Fetched.failed(ENV_TOKEN + " is not set");
        }
        var slash = secretPath.indexOf('/');
        if (slash <= 0 || slash == secretPath.length() - 1) {
            return Fetched.failed(ENV_SECRET_PATH + " must look like <kv-v2 mount>/<path>, got '" + secretPath + "'");
        }
        // KV v2 puts "data" between the mount and the secret path
        var url = address + "/v1/" + secretPath.substring(0, slash) + "/data/" + secretPath.substring(slash + 1);
        try (var client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            var request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("X-Vault-Token", token)
                    .GET();
            if (namespace != null) {
                request.header("X-Vault-Namespace", namespace);
            }
            var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                return Fetched.failed("HTTP " + response.statusCode() + " for " + secretPath);
            }
            var values = new HashMap<String, String>();
            var data = MAPPER.readTree(response.body()).path("data").path("data");
            for (var entry : data.properties()) {
                if (entry.getValue().isValueNode() && !entry.getValue().isNull()) {
                    values.put(entry.getKey(), entry.getValue().asString());
                }
            }
            return new Fetched(Map.copyOf(values), null);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Fetched.failed("interrupted");
        } catch (IOException | RuntimeException e) {
            return Fetched.failed(e.getClass().getSimpleName() + (e.getMessage() == null ? "" : ": " + e.getMessage()));
        }
    }

    record Fetched(Map<String, String> values, String error) {
        static Fetched failed(String error) {
            return new Fetched(Map.of(), error);
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
