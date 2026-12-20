# CorteVideo2Gb

Uma ferramenta profissional e eficiente para manipulação de arquivos de vídeo, otimizada para lidar
com arquivos grandes (como indica o nome do projeto). Desenvolvida em Kotlin, a aplicação foca na
modularidade e escalabilidade, seguindo rigorosamente os princípios **SOLID**.

## 📌 Visão Geral

O **CorteVideo2Gb** oferece um conjunto robusto de ferramentas para processamento de vídeo e áudio.
Seja para cortar segmentos específicos, unir múltiplos clipes, ou analisar metadados de mídia, o
sistema proporciona um fluxo de trabalho seguro, eficiente e fácil de manter.

A arquitetura do projeto foi desenhada visando baixo acoplamento e alta coesão. Cada módulo é
responsável por uma etapa específica do processo de manipulação de mídia, integrando de maneira
transparente as ferramentas de mercado consagradas **FFmpeg** e **MediaInfo** através de uma camada
de abstração sólida e extensível.

## ✨ Funcionalidades (Features)

- ✂️ **Corte de Vídeos (`cut`)**: Extração de trechos específicos de vídeos grandes de forma
  performática e sem perda de qualidade (utilizando *FFmpeg*).
- 🔗 **Junção de Vídeos (`join` & `merge`)**: Concatenação e mesclagem de arquivos de mídia
  preservando sincronia de áudio e vídeo.
- 🎵 **Manipulação de Áudio (`audio`)**: Separação, extração e edição de faixas de áudio nativas dos
  vídeos.
- 📺 **Análise e Tratamento de Mídia (`video` & `analysis`)**: Leitura profunda de metadados
  técnicos (resolução, bitrate, codec), validação de arquivos e geração de relatórios de mídia
  utilizando o *MediaInfo*.
- 🖼️ **Interface Gráfica (`ui`)**: Uma interface amigável utilizando Swing + FlatLaf para facilitar
  a interação do usuário.
- 📦 **Injeção e Gestão de Dependências (`dependencies`)**: Fluxos de inicialização e gestão de
  ciclos de vida dos componentes internos.

## 🏗️ Arquitetura e Fluxo de Dados

O design interno foi pensado utilizando os ideais do **SOLID**, garantindo que cada componente seja
substituível e testável, e ocultando as chamadas de linha de comando:

1. **S (Single Responsibility Principle)**: Cada pacote (e.g., `cut`, `audio`, `merge`) possui
   responsabilidades bem delimitadas. A UI lida puramente com a visualização, enquanto as regras de
   negócio de mídia ficam isoladas das chamadas das bibliotecas CLI.
2. **O (Open/Closed Principle)**: Interfaces e classes abstratas de processamento de mídia permitem
   que o suporte a novos motores de execução (novas versões do FFmpeg ou novas ferramentas) sejam
   adicionados sem modificar a lógica base do negócio.
3. **L (Liskov Substitution Principle)**: Contratos bem definidos para operações em arquivos de
   vídeo garantem comportamentos consistentes e seguros independentemente de ser um processamento de
   áudio ou vídeo.
4. **I (Interface Segregation Principle)**: Interfaces granulares e específicas evitam que os
   componentes dependam de métodos e bibliotecas que não utilizam.
5. **D (Dependency Inversion Principle)**: O pacote `dependencies` e o `ApplicationDependencies.kt`
   gerenciam as instâncias injetáveis, reduzindo o acoplamento direto entre classes de alto nível
   (UI) e a execução de baixo nível do sistema operacional.

### 🔄 Fluxo Principal

1. **Inicialização**: O aplicativo é lançado a partir do `Main.kt`, inicializando as injeções e os
   *wrappers* das bibliotecas pelo `ApplicationDependencies.kt`. Durante esta etapa, o sistema
   automaticamente verifica e pode baixar as ferramentas em falta (FFmpeg/MediaInfo) usando o
   `winget` (em ambientes Windows).
2. **Interação**: A camada `ui` recebe as requisições do usuário (seleção de arquivos, tempos de
   corte, formato de saída).
3. **Validação**: O pacote `analysis` invoca o motor do **MediaInfo** por baixo dos panos para
   verificar a integridade e precisão dos metadados.
4. **Processamento**: Baseado na requisição e na análise técnica prévia, a ação delegada aos módulos
   de domínio invoca de forma assíncrona o **FFmpeg** para o processamento em lote/pesado da mídia.
5. **Finalização**: O resultado é persistido em disco, recursos de sistema liberados, e feedback
   enviado ao usuário através da *UI*.

## 🛠️ Tecnologias Utilizadas

- **Linguagem**: [Kotlin (JVM)](https://kotlinlang.org/) (JDK 25)
- **Motores de Mídia (CLI/Executáveis)**:
  - **[FFmpeg](https://ffmpeg.org/)** (edição, corte, conversão, encoding)
  - **[MediaInfo](https://mediaarea.net/MediaInfo)** (análise estrutural profunda e metadados)
- **Interface Gráfica**: Java Swing + [FlatLaf](https://www.formdev.com/flatlaf/) (UI moderna e temas)
- **Manipulação de Dados**: [kotlinx.serialization](https://github.com/Kotlin/kotlinx.serialization) para parseamento e serialização
  de dados e JSONs.
- **Logging**: [SLF4J](https://www.slf4j.org/) + [Logback](https://logback.qos.ch/) para registros detalhados de operação e *troubleshooting*.
- **Build System**: [Gradle](https://gradle.org/) (Kotlin DSL)

## 📦 Download e Instalação (Windows)

Acesse a página de [**Releases**](https://github.com/Dhionata/CorteVideo2Gb/releases/latest) e escolha o formato preferido:

| Formato | Arquivo | Requisitos |
| :--- | :--- | :--- |
| **Instalador Windows (Recomendado)** | `CorteVideo2Gb-*-windows-x64-installer.msi` | Nenhum (inclui mini-JRE 25 LTS embutida, instala por usuário sem UAC e cria atalhos) |
| **Portátil Windows** | `CorteVideo2Gb-*-windows-x64-portable.zip` | Nenhum (extraia e execute `CorteVideo2Gb.exe`) |
| **Multiplataforma (Leve)** | `CorteVideo2Gb-*.jar` | Java 25+ instalado (`java -jar CorteVideo2Gb-*.jar`) |

> Os hashes **BLAKE3** são publicados na tabela de integridade das notas de cada Release, os hashes **SHA-256** ficam disponíveis nativamente na seção **Assets** do GitHub e a proveniência **SLSA / Sigstore** pode ser verificada via:
> ```bash
> gh attestation verify CorteVideo2Gb-*-windows-x64-installer.msi --owner Dhionata
> ```
>
> Free code signing provided by [SignPath.io](https://signpath.io/), certificate by [SignPath Foundation](https://signpath.org/). Consulte nossa [Política de Assinatura de Código](CODE_SIGNING_POLICY.md).

## 🚀 Desenvolvimento e Compilação Local

### Pré-requisitos
- **Java Development Kit (JDK) 25** configurado no ambiente.

**Importante:** A própria aplicação é responsável por gerenciar e instalar as ferramentas necessárias
(FFmpeg e MediaInfo) via `winget` (no Windows) durante o processo de inicialização, caso não estejam
presentes no sistema.

### Compilação e Execução

1. **Clone este repositório**:
   ```bash
   git clone https://github.com/Dhionata/CorteVideo2Gb.git
   cd CorteVideo2Gb
   ```

2. **Execute o projeto diretamente pelo Gradle**:
   ```bash
   ./gradlew run
   ```
   *(No Windows, utilize `gradlew.bat run`)*

### Construindo o Executável (JAR Standalone)

Para gerar o arquivo `.jar` distribuível do seu projeto, contendo todas as dependências do Kotlin
empacotadas:
```bash
./gradlew jar
```
O arquivo gerado estará localizado em `build/libs/`. Você pode executá-lo em qualquer máquina com o
Java 25 instalado:
```bash
java -jar build/libs/CorteVideo2Gb-*.jar
```

## 🤝 Contribuição

Contribuições são bem-vindas! Se você deseja adicionar suporte a novas flags do FFmpeg, melhorar o
parse do MediaInfo ou aprimorar a interface, por favor:

1. Faça um *fork* do repositório.
2. Crie uma branch para a sua *feature* (`git checkout -b feature/melhoria-ffmpeg`).
3. Siga os padrões **SOLID** na sua implementação (não viole as abstrações da linha de comando).
4. Realize o commit (`git commit -m 'feat: Adiciona suporte a aceleração de hardware NVENC'`).
5. Dê um push na branch (`git push origin feature/melhoria-ffmpeg`).
6. Abra um **Pull Request**.

## 📄 Licença

Distribuído sob a licença **GNU General Public License v3.0 (GPL-3.0)**. Consulte [LICENSE](LICENSE) para detalhes.
Desenvolvido por **Dhionata** — você pode usar, baixar e modificar livremente, mantendo os créditos originais, o registro de alterações e a mesma licença aberta em redistribuições.
