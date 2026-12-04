# pc-remote

Controle remoto do PC pelo celular: touchpad, teclado, volume/mídia, atalhos de sites
(Netflix, YouTube...), busca e botão de desligar. Feito com Spring Boot + JNA (user32.dll).
Só funciona em **Windows**.

## Como funciona

O PC roda um servidor Spring Boot (porta `8765`). O celular abre uma página web servida por ele
e cada botão chama a API REST (`/api/**`), que simula mouse/teclado reais com a `user32.dll`.

| Recurso | Endpoint |
|---|---|
| Mover mouse | `POST /api/mouse/move` `{dx, dy}` |
| Clique | `POST /api/mouse/click` `{button: left\|right\|double}` |
| Rolar | `POST /api/mouse/scroll` `{amount}` |
| Tecla / atalho | `POST /api/key` `{combo: "ctrl+w"}` |
| Digitar texto | `POST /api/text` `{text, enter}` (cola via área de transferência) |
| Mídia | `POST /api/media/{volume_up\|volume_down\|mute\|play_pause\|next\|prev\|stop}` |
| Abrir site | `POST /api/open` `{url}` (só http/https) |
| Energia | `POST /api/power/{shutdown\|cancel\|lock}` |

## Segurança

- Todo `/api/**` exige o header `X-Pin` com o PIN configurado.
- Só aceita IPs da rede local (loopback, 192.168.x, 10.x, 172.16-31.x). IP público recebe 403.
- 5 PINs errados seguidos bloqueiam aquele IP por 1 minuto.
- O app **não inicia** enquanto o PIN for `CHANGE_ME`.
- Não exponha a porta 8765 na internet (nada de port forwarding no roteador).

## Rodando

Requisitos: JDK 17+ e Maven (ou abra o projeto no IntelliJ/VS Code e rode `PcRemoteApplication`).

1. Defina o PIN em `src/main/resources/application.properties` (`remote.pin=...`)
   ou na variável de ambiente `REMOTE_PIN`.
2. `mvn spring-boot:run` (ou dê duplo clique em `iniciar.bat`).
3. O console mostra o endereço, algo como `http://192.168.1.132:8765`.
4. No celular (mesmo Wi-Fi), abra esse endereço, digite o PIN e use.
5. Na primeira execução o Windows pergunta sobre o firewall para o Java: permita **Rede privada**.

Dica: no iPhone, "Compartilhar → Adicionar à Tela de Início" vira um ícone de app.

## Limitações conhecidas

- Janelas abertas como administrador ignoram teclas/cliques de um app sem privilégio.
- Enviar texto usa a área de transferência (sobrescreve o que estiver copiado).
- Com o PC bloqueado, o Windows não aceita mouse/teclado simulados.

## Testes

`mvn test` roda os testes do filtro de autenticação (PIN, rede local, bloqueio por tentativas).
