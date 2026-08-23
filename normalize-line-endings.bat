@echo off
setlocal enabledelayedexpansion

echo ===================================================
echo   Configurando Padrao de Quebra de Linha (LF)
echo ===================================================

echo [1/4] Configurando Git Global (core.autocrlf = false, core.eol = lf)...
git config --global core.autocrlf false
git config --global core.eol lf

echo [2/4] Configurando Git Local deste repositorio...
git config core.autocrlf false
git config core.eol lf

echo [3/4] Renormalizando arquivos do repositorio com base no .gitattributes...
git add --renormalize .

echo [4/4] Concluido! Status dos arquivos modificados:
git status -s

echo.
echo ===================================================
echo   Processo finalizado com sucesso!
echo   Arquivos convertidos para LF de acordo com .gitattributes.
echo   Caso deseje confirmar as mudancas, execute:
echo     git commit -m "chore: padronizar quebras de linha para LF"
echo ===================================================
pause
