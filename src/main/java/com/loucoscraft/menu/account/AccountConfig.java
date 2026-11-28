package com.loucoscraft.menu.account;

/**
 * Endereço e chave pública do Supabase (o mesmo do site, em loucoscraft-site/js/config.js).
 *
 * A chave "anon" é pública por desenho: quem protege os dados é o RLS do banco, não o sigilo da chave.
 *
 * NUNCA coloque aqui a service_role, o PLUGIN_SECRET, tokens do Mercado Pago ou qualquer outro segredo:
 * qualquer pessoa consegue abrir um .jar e ler o que estiver dentro.
 */
public final class AccountConfig {

    public static final String SUPABASE_URL = "https://udmyndnyngguqwdfufky.supabase.co";
    public static final String SUPABASE_ANON_KEY =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJzdXBhYmFzZSIsInJlZiI6InVkbXluZG55bmdndXF3ZGZ1Zmt5Iiwicm9sZSI6ImFub24iLCJpYXQiOjE3OTA5OTE5MDEsImV4cCI6MjEwNjU2NzkwMX0.Sdd7t8Sos4U3K7S9QVmKPkwCqDfznbtL57-fN5x3khw";

    private AccountConfig() {
    }
}
