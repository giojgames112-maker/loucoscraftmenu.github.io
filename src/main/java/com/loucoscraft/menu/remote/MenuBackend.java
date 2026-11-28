package com.loucoscraft.menu.remote;

/**
 * Endereço e chave pública do projeto Supabase "loucoscraft-menu", que guarda só a configuração do menu.
 * É um projeto SEPARADO do Supabase do site (esse continua em account/AccountConfig, usado no login).
 *
 * A chave "publishable" é pública por desenho: o que protege os dados é o RLS do banco. Ela só consegue
 * LER a configuração; escrever exige estar logado como administrador no painel.
 *
 * NUNCA coloque aqui a chave secreta (service_role / secret key) nem qualquer outro segredo:
 * qualquer pessoa consegue abrir um .jar e ler o que estiver dentro.
 */
final class MenuBackend {

    static final String URL = "https://xqkbtowtyaylqergcbqb.supabase.co";
    static final String PUBLIC_KEY = "sb_publishable_T1WHjuu085XfsVkhv-83Jw_e4kCvRAw";

    private MenuBackend() {
    }
}
