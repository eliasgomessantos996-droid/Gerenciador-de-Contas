# Gerenciador de Contas

App Android para cuidar das suas contas secundárias do Roblox no **Blox Fruits**: guarda nome, senha e frutas de cada uma, avisa quando já dá para rodar outra fruta e ajuda a decidir as trocas.

![Telas do app: contador de tempo com a loja, lista de contas, conta bloqueada, ficha de uma fruta, calculadora de trocas, resumo dos giros, frutas e widget](docs/telas.webp)

## O que ele faz

- **Contas**: nome, senha, anotações e uma cor para cada conta. Dá para copiar o nome e a senha com um toque e ver quanto valem as frutas de cada uma.
- **Contador de tempo**: rodou a fruta no jogo? Toque em **Feito**. A conta fica bloqueada por 2 horas e o celular avisa quando ela libera, mesmo com o app fechado ou depois de reiniciar o aparelho.
- **Resumo dos giros**: diga qual fruta saiu e se você guardou ou jogou fora. O app mostra os giros de cada dia e quantas vezes cada fruta já saiu para você.
- **Loja**: um contador mostra quanto falta para a loja de frutas atualizar, o que acontece a cada 4 horas (1h, 5h, 9h, 13h, 17h e 21h no horário de Brasília). Toque no sino para ser avisado e escolha em quais horários. O aviso lembra das frutas da sua **lista de desejos**.
- **Ficha da fruta**: as 47 frutas do jogo já vêm cadastradas, com imagem, raridade, valor de troca, procura, preço no jogo e em Robux, chance de aparecer na loja e ataques.
- **Calculadora de trocas**: monte os dois lados e veja quem sai ganhando, em valor e em porcentagem. Ela também avisa quando a diferença de preço passa do que o jogo costuma aceitar.
- **Widget**: mostra na tela inicial do celular quais contas já estão liberadas e quanto falta para as outras.
- **Presentes de Natal**: até o evento acabar, em 4 de janeiro de 2027, um contador mostra quando cai o próximo presente no Polo Norte e avisa 10 minutos antes.
- **Cópia de segurança**: salva tudo em um arquivo protegido por senha, para trocar de celular.

Funciona sem internet. O app nem pede permissão para usar a rede: os dados ficam só no seu celular, com as senhas criptografadas por uma chave que não sai do aparelho.

### De onde vêm os números

- **Valor de troca**: já vem no app, com a [lista da Blox Fruits Wiki em russo](https://blox-fruits.fandom.com/ru/wiki/Тир-Лист), feita por fãs, de 28 de dezembro de 2026. O jogo não tem valores oficiais. As 16 frutas que custam menos de 1 milhão não estão nessa lista, então o app usa o preço delas na loja do jogo. Como ele não usa internet, a lista só muda em uma versão nova do app. Se um valor mudar antes disso, digite o novo na ficha da fruta: ele passa a valer no lugar do da wiki, e o app avisa quando está velho.
- **Chance na loja**: é uma estimativa, contada no histórico da Blox Fruits Wiki (1.873 trocas da loja em um ano). O jogo não divulga as chances, nem as da loja, nem as do giro.
- **Limite de 40% nas trocas**: é o que a comunidade observou, não uma regra publicada pelo jogo.

## Instalar

1. Baixe no celular o arquivo [`apk/gerenciador-de-contas.apk`](apk/gerenciador-de-contas.apk) (Android 8 ou mais novo).
2. Abra o arquivo. Se o Android pedir, permita instalar apps dessa fonte. O Play Protect pode avisar que não conhece o app, porque ele não vem da Play Store.
3. No primeiro **Feito**, aceite as notificações.

**O celular disse que o desenvolvedor não é verificado?** Desde setembro de 2026 o Android está apertando essa regra no Brasil. Para liberar, ative as opções do desenvolvedor, abra **Configurações → Sistema → Opções do desenvolvedor** e ligue **Permitir apps de desenvolvedores não verificados**. O Google exige uma espera de 24 horas, só na primeira vez; depois é só tocar em **Instalar mesmo assim**. O passo a passo oficial está na [Ajuda do Android](https://support.google.com/android/answer/17588095?hl=pt-BR).

Se os avisos atrasarem, abra **Ajustes** (a engrenagem na aba Contas) e ative **Bateria sem restrição**. Em celulares Xiaomi, Redmi e Poco, ative também o **Início automático** nas informações do app.

> [!IMPORTANT]
> Desinstalar o app apaga as contas. Antes de trocar de celular ou desinstalar, use **Ajustes → Salvar cópia**. Sem a senha da cópia, o arquivo não abre.

## Mexer no código

Kotlin, Jetpack Compose e Room. Precisa do JDK 21 e do Android SDK 36.

```bash
./gradlew assembleDebug          # APK de teste
./gradlew testDebugUnitTest      # testes
./gradlew testDebugUnitTest --tests '*ScreensTest' -Pscreenshots   # fotos das telas em app/build/screens
```

**Fruta nova no jogo:** coloque a imagem em `app/src/main/res/drawable-nodpi/fruit_<id>.webp` e adicione uma linha em [`FruitCatalog.kt`](app/src/main/java/com/gerenciadordecontas/domain/FruitCatalog.kt).

**Valores de troca novos:** atualize a tabela e a data em [`ValueList.kt`](app/src/main/java/com/gerenciadordecontas/domain/ValueList.kt).

**Versão nova:** aumente `versionCode` e `versionName` em `app/build.gradle.kts` e rode `./gradlew assembleRelease`. Para a atualização instalar por cima da versão antiga sem perder os dados, ela precisa ser assinada com a mesma chave. A chave não está aqui, porque o repositório é público: coloque `gerenciador-de-contas.jks` e `keystore.properties` na raiz do projeto antes de compilar.

## Créditos

Projeto de fã, sem ligação com o Roblox ou com a Gamer Robot. As imagens das frutas pertencem aos criadores do Blox Fruits e vieram da [Blox Fruits Wiki](https://blox-fruits.fandom.com/wiki/Blox_Fruits). Os preços, os ataques (traduzidos e resumidos) e o histórico da loja também são da wiki. Os valores de troca são uma adaptação da lista [Тир-Лист](https://blox-fruits.fandom.com/ru/wiki/Тир-Лист), feita por Mirozvorec1 e OswinDeira na wiki em russo. Esses dados são de dezembro de 2026 e estão sob a licença [CC BY-SA 3.0](https://creativecommons.org/licenses/by-sa/3.0/deed.pt-br), que vale também para a tabela de valores deste repositório.

Fontes [Rubik](https://github.com/googlefonts/rubik) e [JetBrains Mono](https://github.com/JetBrains/JetBrainsMono) (OFL), ícones [Material Symbols](https://github.com/google/material-design-icons) (Apache 2.0).
