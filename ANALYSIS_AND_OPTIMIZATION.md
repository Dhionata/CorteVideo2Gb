# Análise e Otimização dos Fluxos do MenuOption

Este documento apresenta uma análise detalhada de cada fluxo de operação definido no `MenuOption` e propõe melhorias de desempenho sem alterar a lógica de processamento
principal.

## 1. CUT (Corte de Vídeo)

**Classe Responsável:** `FfmpegCutter`

**Fluxo Atual:**

1. Converte o arquivo para MP4 (se necessário) usando `ConverterMp4`.
2. Calcula o tempo de segmento baseado no bitrate.
3. Executa o comando `ffmpeg` com `-f segment` para dividir o vídeo.
4. Verifica se os segmentos estão abaixo do tamanho limite. Se não, reduz o tempo de segmento e tenta novamente.
 
**Análise de Desempenho:**

* A conversão inicial para MP4 pode ser demorada e desnecessária se o formato de entrada já for compatível com o corte direto (embora o corte preciso geralmente funcione
  melhor em MP4/MKV).
* O loop de "tentativa e erro" para encontrar o tamanho do segmento pode ser ineficiente, pois reprocessa o arquivo várias vezes se a estimativa inicial for ruim.
* O uso de `-c copy` é excelente para velocidade, pois evita re-codificação.

**Proposta de Melhoria:**

* **Evitar conversão desnecessária:** Verificar se o container de entrada suporta corte direto sem conversão prévia para MP4, ou converter apenas se estritamente necessário.
* **Melhorar estimativa de segmento:** Usar uma margem de segurança maior ou um algoritmo de busca binária mais inteligente para o tempo de segmento, reduzindo o número de
  retentativas.
* **Paralelismo (Limitado):** O corte sequencial é difícil de paralelizar com um único comando ffmpeg, mas a verificação de tamanho dos arquivos resultantes é rápida.

---

## 2. MERGE (Mesclagem de Áudio/Vídeo)

**Classe Responsável:** `FfprobeAudioMerger`

**Fluxo Atual:**

1. Analisa dois arquivos de entrada.
2. Permite ao usuário selecionar streams de áudio.
3. Converte streams de áudio não suportados para FLAC individualmente.
4. Executa um comando `ffmpeg` complexo para mapear vídeo de um arquivo e áudios selecionados (convertidos ou não) para um novo arquivo.
5. Usa `-c:v copy` para o vídeo.

**Análise de Desempenho:**

* A conversão de áudio stream por stream (`processSelectedStreams`) é feita sequencialmente antes do comando principal.
* O comando final faz a cópia do vídeo e dos áudios.

**Proposta de Melhoria:**

* **Conversão de Áudio em Paralelo:** Se houver múltiplos streams de áudio que precisam de conversão para FLAC, esses processos podem ser executados em paralelo (threads
  separadas), já que são independentes.
* **Pipe de Processamento:** Em vez de criar arquivos FLAC temporários e depois mesclar, poderia-se usar *pipes* nomeados ou complex filter chains para converter e mesclar em
  um único comando, economizando I/O de disco. No entanto, isso aumenta a complexidade do comando. Manter arquivos temporários é mais seguro, mas o paralelismo na criação
  deles é o ganho mais óbvio.

---

## 3. JOIN (União de Arquivos)

**Classe Responsável:** `FfmpegJoin`

**Fluxo Atual:**

1. Recebe uma lista de arquivos.
2. Usa `filter_complex` com `concat` para unir vídeo e áudio.
3. Re-codifica o vídeo (`-c:v` selecionado pelo usuário, preset `slow`, crf 22) e áudio (`-c:a aac`).

**Análise de Desempenho:**

* O uso do filtro `concat` força a re-codificação de todo o vídeo, o que é extremamente lento (`preset slow`).
* Se os arquivos tiverem exatamente os mesmos codecs e parâmetros, o `concat demuxer` (arquivo de texto com lista de arquivos) permitiria unir sem re-codificação (`-c copy`),
  o que seria instantâneo em comparação.

**Proposta de Melhoria:**

* **Verificação de Compatibilidade para Copy:** Implementar uma verificação prévia. Se todos os vídeos tiverem a mesma resolução, codec, timebase e framerate, usar o método
  `concat demuxer` (arquivo .txt input) com `-c copy`. Isso transformaria uma operação de horas em segundos.
* **Hardware Acceleration:** Se a re-codificação for inevitável (arquivos diferentes), garantir que o codec selecionado suporte aceleração de hardware (NVENC, QSV) e que as
  flags corretas estejam sendo passadas. O preset `slow` em CPU é um gargalo enorme. Permitir ao usuário escolher um preset mais rápido (`medium` ou `fast`) se a qualidade
  máxima não for crítica.

---

## 4. SUBTITLE (Hardcode de Legendas)

**Classe Responsável:** `FfmpegVideoSubtitle`

**Fluxo Atual:**

1. Copia o arquivo de legenda para a pasta do vídeo se necessário.
2. Usa filtro `-vf subtitles=...` ou `-vf ass=...`.
3. Re-codifica o vídeo (obrigatório para hardsub) com preset `slow`.
4. Converte áudios não suportados para FLAC ou copia.

**Análise de Desempenho:**

* Hardcoding exige re-codificação de vídeo frame a frame. O gargalo é a CPU/GPU.
* Preset `slow` é o padrão hardcoded.

**Proposta de Melhoria:**

* **Aceleração de Hardware:** Garantir que o filtro de legendas funcione bem com decodificação/codificação por hardware. Muitas vezes, o filtro de legendas requer que o frame
  esteja na memória da CPU (software decode -> burn subtitle -> hardware encode), o que pode ser um gargalo.
* **Soft Subtitles (Alternativa):** Se o objetivo for apenas "ter legendas", adicionar a legenda como um stream (`-c:s mov_text` ou `-c:s copy`) sem queimar no vídeo é
  instantâneo (`-c:v copy`). O fluxo atual é explicitamente "hardSubtitles", mas vale notar que soft subs são muito mais performáticos.
* **Otimização de Áudio:** Paralelizar a conversão de áudio se houver múltiplos streams, similar ao MERGE.

---

## 5. AUDIO_ADJUSTMENT (Sincronização de Áudio)

**Classe Responsável:** `FfmpegAudioAdjustment`

**Fluxo Atual:**

1. Aplica filtro `asetpts` para ajustar o timestamp do áudio.
2. Re-codifica o áudio ajustado para FLAC.
3. Copia o vídeo (`-c:v copy`).

**Análise de Desempenho:**

* O vídeo é copiado, o que é bom.
* O áudio é reprocessado.

**Proposta de Melhoria:**

* **Evitar Re-codificação Desnecessária:** O ajuste de PTS (Presentation Time Stamp) muitas vezes pode ser feito apenas alterando metadados ou usando bitstream filters sem
  re-codificar o áudio (ex: `-itsoffset` no input), mantendo o codec original (copy). Se o filtro `asetpts` for estritamente necessário, a re-codificação é inevitável, mas o
  uso de `-itsoffset` no input do ffmpeg poderia deslocar o áudio sem tocar nos dados comprimidos.

---

## 6. RECODE (Re-codificação)

**Classe Responsável:** `FfmpegFileRecoder`

**Fluxo Atual:**

1. Calcula bitrate alvo baseado no tamanho desejado.
2. Executa ffmpeg com o codec escolhido e preset (geralmente `slower` ou `p7`).

**Análise de Desempenho:**

* Processo limitado puramente pela velocidade do encoder.

**Proposta de Melhoria:**

* **Passo Único vs Dois Passos:** Para atingir um tamanho de arquivo exato, métodos de 2 passos (2-pass encoding) são mais precisos, mas levam o dobro do tempo. O método atual
  parece ser 1 passo com bitrate fixo (CBR/ABR), o que é razoável para velocidade.
* **Ajuste de Preset:** Permitir configuração de preset. `slower` é muito agressivo para ganhos marginais de compressão. Mudar para `medium` ou `slow` pode dobrar a velocidade
  com perda visual imperceptível.

---

## 7. CHANGE_EXTENSION (Troca de Extensão)

**Classe Responsável:** `ChangeExtensionDefault`

**Fluxo Atual:**

1. Apenas renomeia o arquivo (`File.renameTo`).

**Análise de Desempenho:**

* Operação de sistema de arquivos instantânea.

**Proposta de Melhoria:**

* **Nenhuma.** Já é O(1). Apenas nota-se que renomear um .mkv para .mp4 sem remuxing pode tornar o arquivo ilegível em alguns players, mas a operação em si é otimizada.

---

## 8. QUALITY_CALCULATION (Cálculo de Qualidade)

**Classe Responsável:** `QualityCalculatorDefault`

**Fluxo Atual:**

1. Executa ffmpeg com filtros de comparação (SSIM, PSNR, VMAF).
2. Processa todo o vídeo frame a frame.

**Análise de Desempenho:**

* Processar o vídeo inteiro é lento.

**Proposta de Melhoria:**

* **Amostragem:** Para uma estimativa rápida, poderia-se calcular a métrica apenas em amostras do vídeo (ex: 1 minuto do meio, ou frames salteados), se a precisão absoluta não
  for crítica.
* **Filtros Otimizados:** Garantir que a decodificação dos dois vídeos ocorra da forma mais eficiente possível.

---

## 9. CONVERT_TO_MP4 (Conversão para MP4)

**Classe Responsável:** `FfmpegConverterMp4`

**Fluxo Atual:**

1. Analisa o arquivo.
2. Converte áudios não suportados para FLAC.
3. Se o codec de vídeo não for suportado, re-codifica (via `VideoFlacCombiner`).
4. Se suportado, copia (`-c:v copy`).
5. Muxa tudo em um novo MP4.

**Análise de Desempenho:**

* Similar ao MERGE. A conversão de áudios é sequencial.

**Proposta de Melhoria:**

* **Paralelismo de Áudio:** Converter múltiplos streams de áudio em paralelo.
* **Verificação Rápida:** Se o arquivo já for MP4 e tiver codecs compatíveis, retornar imediatamente (já implementado, mas pode ser refinado para evitar análise profunda se a
  extensão e metadados básicos já indicarem compatibilidade).

---

## Resumo das Otimizações Propostas

1. **JOIN:** Implementar `concat demuxer` para evitar re-codificação quando possível. (Maior ganho potencial).
2. **MERGE / CONVERT_TO_MP4 / SUBTITLE:** Paralelizar conversões de áudio independentes.
3. **AUDIO_ADJUSTMENT:** Tentar usar `-itsoffset` para evitar re-codificação de áudio.
4. **CUT:** Otimizar busca de tamanho de segmento e evitar conversão prévia.
5. **Geral:** Revisar presets de encoder (`slow` -> `medium`) onde a velocidade for prioritária sobre a compressão máxima.
