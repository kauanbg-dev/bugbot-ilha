# Bugbot Ilha

Uma "ilha" flutuante para Android (testada no Galaxy A35): dois olhinhos ao redor da câmera frontal.
Ao tocar, ela abre e mostra bateria do celular e dos fones, clima, próximo alarme e jogos de futebol ao vivo.

## Como atualizar sem reinstalar o app

O visual da ilha (olhos, expressões, painel) é a página [`docs/island.html`](docs/island.html),
servida pelo GitHub Pages em `https://kauanbg-dev.github.io/bugbot-ilha/island.html`.
O app carrega essa página ao ligar a ilha. Para mudar o visual, edite `docs/island.html`, faça push em `main`
e desligue/ligue a ilha no celular (o GitHub Pages pode levar alguns minutos para publicar).
Sem internet, o app usa a cópia que vai dentro do APK.

Mudanças no código nativo (`android/`) pedem um APK novo.

## Instalar / atualizar o APK

Baixe `https://kauanbg-dev.github.io/bugbot-ilha/BugbotIlha.apk` no celular e instale por cima do app antigo.
O Android só atualiza se o APK novo for assinado com a mesma chave; o `debug.keystore` não fica no repositório.

## Configurar o GitHub Pages (uma vez)

Settings → Pages → Source: *Deploy from a branch* → Branch `main`, pasta `/docs`.
O Pages gratuito exige repositório público.

## Compilar

```bash
cd android
echo "sdk.dir=/caminho/do/android-sdk" > local.properties
gradle assembleDebug
```

## BG Finance dentro da ilha

Com a ilha aberta, deslize para o lado (ou toque nas abas) para alternar entre **Ilha** (bateria, clima, alarme, jogos) e **BG Finance** (saldo, receitas e despesas).
Os lançamentos ficam no celular (localStorage da página).

### Sugestões a partir de notificações do banco

O app lê notificações de apps de banco, carteiras e SMS, procura um valor em reais e uma palavra de compra ou recebimento e cria uma **sugestão**.
A ilha fechada mostra uma bolinha com a quantidade; ao abrir, você escolhe **Adicionar**, **Editar** ou ignorar.

- Tudo roda no celular. Só valor, descrição curta e banco são guardados, nunca o texto inteiro da notificação.
- Ative em Configurações > Notificações > Acesso às notificações (no Android 13+ pode ser preciso, antes, em Info do app > ⋮ > *Permitir configurações restritas*).
- O reconhecimento de texto está em `android/app/src/main/java/dev/bugbot/island/BankParser.java`.
