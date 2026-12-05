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
| Listar monitores | `GET /api/monitors` (inclui em qual está a janela ativa) |
| Mover janela ativa | `POST /api/monitor/move` `{target: 1..N}` ou `POST /api/monitor/next` |
| Reiniciar o app | `POST /api/app/restart` (só quando roda pelo .jar) |

## Segurança

- Todo `/api/**` exige o header `X-Pin` com o PIN configurado.
- Só aceita IPs da rede local (loopback, 192.168.x, 10.x, 172.16-31.x). IP público recebe 403.
- 5 PINs errados seguidos bloqueiam aquele IP por 1 minuto.
- Sem PIN definido o app sobe **travado** (a API responde 503) até você escolher um pelo ícone da bandeja.
- O PIN fica em `%APPDATA%\pc-remote\settings.properties`, fora do projeto (não vai para o Git).
- Não exponha a porta 8765 na internet (nada de port forwarding no roteador).

## Instalando (roda escondido, na bandeja)

Requisitos: JDK 17+ e Maven.

1. Dê duplo clique em **`instalar.bat`**: gera `target\pc-remote.jar` e abre o app.
2. Aparece um ícone verde na bandeja do Windows (perto do relógio; pode estar na setinha ^).
   Na primeira vez ele pede para você **definir o PIN** e liga o **início com o Windows**
   (cria `pc-remote.vbs` na pasta Inicializar). Nenhum cmd fica aberto.
3. **Duplo clique** no ícone abre o painel; **botão direito** abre o menu:
   endereços para o celular (com botão Copiar), mudar PIN, iniciar com o Windows (liga/desliga),
   abrir pasta de logs, **Reiniciar** e **Sair**.
4. No celular (mesmo Wi-Fi), abra o endereço do painel, digite o PIN e use.
   Na aba **Energia** tem "Reiniciar o app do controle", para reiniciar sem tocar no PC.
5. Na primeira execução o Windows pergunta sobre o firewall para o Java: permita **Rede privada**.

Para atualizar o código: **Sair** pelo ícone, rode `instalar.bat` de novo (o Windows não deixa
sobrescrever o .jar enquanto o app está aberto).

Logs: `%APPDATA%\pc-remote\pc-remote.log` (como o app não tem console, é lá que aparecem os erros).

### Modo desenvolvimento

`iniciar.bat` (ou `mvn spring-boot:run`) roda com console e também mostra o ícone. Nesse modo
**Reiniciar** e **Iniciar com o Windows** ficam indisponíveis (precisam do .jar). Não rode os dois
ao mesmo tempo: a porta 8765 é uma só.

Dica: no iPhone, "Compartilhar → Adicionar à Tela de Início" vira um ícone de app.

## Mover janela entre monitores

Na aba **Monitor** do celular aparece o mapa dos monitores, na posição real em que estão no Windows.
Toque no monitor de destino (ou em "Próximo monitor") e a **janela que está em foco no PC** vai para lá.
Funciona com qualquer número de monitores. Os números seguem a ordem da esquerda para a direita.

## Limitações conhecidas

- Mover a janela leva o navegador inteiro, com todas as abas. Para mover só um filme, abra-o em uma janela própria.
- Vídeo em tela cheia dentro do navegador (tecla `F` do player) pode não acompanhar a mudança: saia da tela cheia, mova e entre de novo.

- Janelas abertas como administrador ignoram teclas/cliques de um app sem privilégio.
- Enviar texto usa a área de transferência (sobrescreve o que estiver copiado).
- Com o PC bloqueado, o Windows não aceita mouse/teclado simulados.

## Testes

`mvn test` roda os testes do filtro de autenticação (PIN, rede local, bloqueio por tentativas),
do PIN salvo/trocado, do app sem PIN definido e do comando de reinício. Os testes usam uma pasta
temporária para as configurações, então não mexem no seu PIN de verdade.
