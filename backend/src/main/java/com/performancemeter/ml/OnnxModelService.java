package com.performancemeter.ml;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtException;
import ai.onnxruntime.OrtSession;
import com.performancemeter.catalog.Json;
import com.performancemeter.config.PmProperties;
import com.performancemeter.ml.ModelArtifacts.CausalMap;
import com.performancemeter.ml.ModelArtifacts.ModelCard;
import com.performancemeter.ml.ModelArtifacts.TargetCard;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Carica i modelli ONNX esportati dalla pipeline Python ("train once → serve in Java") ed esegue l'inferenza in-process.
 * Le sessioni ONNX Runtime sono thread-safe: un'unica istanza serve tutte le richieste.
 */
@Service
public class OnnxModelService implements AutoCloseable {

    private static final Logger log = LoggerFactory.getLogger(OnnxModelService.class);

    public enum Variant { POINT, P10, P90 }

    private final OrtEnvironment env = OrtEnvironment.getEnvironment();
    private final Map<String, Map<Variant, OrtSession>> sessions = new HashMap<>();
    private final ModelCard card;
    private final CausalMap causalMap;
    private final Path dir;

    public OnnxModelService(PmProperties props) throws OrtException {
        this.dir = Path.of(props.ml().modelsDir()).toAbsolutePath().normalize();
        if (!Files.exists(dir.resolve("model_card.json"))) {
            throw new IllegalStateException("Modelli ML non trovati in " + dir
                    + ". Eseguire la pipeline: cd ml && .venv\\Scripts\\python -m pm_ml.train (oppure impostare PM_MODELS_DIR)");
        }
        this.card = Json.file(dir.resolve("model_card.json"), ModelCard.class);
        this.causalMap = Json.file(dir.resolve("causal_map.json"), CausalMap.class);
        try (OrtSession.SessionOptions opts = new OrtSession.SessionOptions()) {
            opts.setIntraOpNumThreads(1);
            for (Map.Entry<String, TargetCard> t : card.targets().entrySet()) {
                Map<Variant, OrtSession> m = new HashMap<>();
                m.put(Variant.POINT, env.createSession(dir.resolve(t.getValue().files().get("point")).toString(), opts));
                m.put(Variant.P10, env.createSession(dir.resolve(t.getValue().files().get("p10")).toString(), opts));
                m.put(Variant.P90, env.createSession(dir.resolve(t.getValue().files().get("p90")).toString(), opts));
                sessions.put(t.getKey(), m);
            }
        }
        log.info("Modelli ML caricati da {} (versione {}, target {})", dir, card.modelVersion(), card.targets().keySet());
    }

    public ModelCard card() {
        return card;
    }

    public CausalMap causalMap() {
        return causalMap;
    }

    public List<String> features() {
        return card.features();
    }

    public List<String> targets() {
        return causalMap.targets().stream().map(ModelArtifacts.TargetSpec::name).toList();
    }

    public double conformalOffset(String target) {
        return card.targets().get(target).interval().conformalOffset();
    }

    public Predictor predictor(String target, Variant variant) {
        OrtSession s = sessions.get(target).get(variant);
        if (s == null) {
            throw new IllegalArgumentException("Target sconosciuto: " + target);
        }
        return rows -> run(s, rows);
    }

    private double[] run(OrtSession session, float[][] rows) {
        String input = session.getInputNames().iterator().next();
        try (OnnxTensor tensor = OnnxTensor.createTensor(env, rows);
             OrtSession.Result result = session.run(Map.of(input, tensor))) {
            float[][] out = (float[][]) result.get(0).getValue();
            double[] y = new double[out.length];
            for (int i = 0; i < out.length; i++) {
                y[i] = out[i][0];
            }
            return y;
        } catch (OrtException e) {
            throw new IllegalStateException("Errore di inferenza ONNX", e);
        }
    }

    @PreDestroy
    @Override
    public void close() {
        sessions.values().forEach(m -> m.values().forEach(s -> {
            try {
                s.close();
            } catch (OrtException e) {
                log.warn("Chiusura sessione ONNX fallita", e);
            }
        }));
    }
}
