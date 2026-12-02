package io.github.gcp007ops.obsync;

import org.json.JSONObject;

/** Dados de exemplo das telas que dependem de conta, só para conferência visual em build de depuração. */
final class Demo {
    static final String VAULT = "/storage/emulated/0/Documents/demo-vault";
    private Demo() {}
    static JSONObject remote() throws Exception {
        return new JSONObject("{\"vaults\":[{\"id\":\"a1\",\"name\":\"ThinkBox\",\"region\":\"Américas\"},{\"id\":\"b2\",\"name\":\"Pessoal\",\"region\":\"Europa\"}],\"shared\":[{\"id\":\"c3\",\"name\":\"Escritório (compartilhado)\"}]}");
    }
    static JSONObject config() throws Exception {
        return new JSONObject("{\"vaultName\":\"ThinkBox\",\"vaultPath\":\"" + VAULT + "\",\"syncMode\":\"pull-only\",\"conflictStrategy\":\"conflict\",\"deviceName\":\"SM-X910\",\"fileTypes\":[\"image\",\"pdf\"],\"configs\":[],\"excludedFolders\":[\"Arquivo\",\"Transitorios/Execucoes\"]}");
    }
}
