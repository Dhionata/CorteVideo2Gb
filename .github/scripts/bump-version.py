import re
import subprocess
import sys

def run_cmd(cmd):
    result = subprocess.run(cmd, stdout=subprocess.PIPE, stderr=subprocess.PIPE, text=True, shell=True)
    return result.stdout.strip(), result.stderr.strip(), result.returncode

def get_latest_tag():
    # Busca a tag mais recente que comece com 'v' e contenha números separados por pontos
    stdout, _, code = run_cmd('git describe --tags --match "v[0-9]*" --abbrev=0')
    if code == 0 and stdout:
        return stdout
    return None

def get_commits_since(tag):
    if tag:
        # Pega as mensagens de commits entre a tag e o HEAD com delimitador especial
        cmd = f'git log {tag}..HEAD --format="===COMMIT_START===%n%B"'
    else:
        # Se não há tag, pega os últimos 50 commits
        cmd = 'git log -n 50 --format="===COMMIT_START===%n%B"'
    stdout, _, _ = run_cmd(cmd)
    if not stdout:
        return []
    commits = stdout.split("===COMMIT_START===\n")
    return [c.strip() for c in commits if c.strip()]

def parse_version(version_str):
    # Remove o prefixo 'v' se houver
    version_str = version_str.lstrip('v')
    parts = version_str.split('.')
    ints = []
    for p in parts:
        try:
            ints.append(int(p))
        except ValueError:
            ints.append(0)
    # Garante o padrão x.x.x.x (4 dígitos)
    while len(ints) < 4:
        ints.append(0)
    return ints[:4]

def determine_bump(commit_messages):
    if not commit_messages:
        return "REVISION" # Bônus de revisão caso não haja commits novos ou identificáveis
    
    has_breaking = False
    has_feat = False
    has_fix = False
    has_conventional = False
    
    # Regex para conventional commits, ex: feat(core)!: ou fix: ou chore!:
    header_re = re.compile(r'^([a-zA-Z0-9_-]+)(?:\([^)]+\))?(!?):')
    
    for msg in commit_messages:
        lines = msg.split('\n')
        if not lines:
            continue
        header = lines[0].strip()
        
        # Verifica breaking change no rodapé ou corpo do commit
        if "BREAKING CHANGE" in msg or "BREAKING-CHANGE" in msg:
            has_breaking = True
            has_conventional = True
            continue
            
        m = header_re.match(header)
        if m:
            has_conventional = True
            type_str = m.group(1).lower()
            excl = m.group(2)
            
            if excl == '!':
                has_breaking = True
            elif type_str == 'feat':
                has_feat = True
            elif type_str == 'fix':
                has_fix = True
            # Outros tipos convencionais (docs, style, refactor, perf, test, chore, build)
            # incrementam apenas a revisão.
            
    if has_breaking:
        return "MAJOR"
    elif has_feat:
        return "MINOR"
    elif has_fix:
        return "PATCH"
    else:
        return "REVISION"

def main():
    gradle_file = 'build.gradle.kts'
    current_version_in_file = None
    
    try:
        with open(gradle_file, 'r', encoding='utf-8') as f:
            content = f.read()
    except FileNotFoundError:
        print(f"Erro: Arquivo {gradle_file} não encontrado.")
        sys.exit(1)
    
    version_match = re.search(r'version\s*=\s*"([^"]+)"', content)
    if version_match:
        current_version_in_file = version_match.group(1)
    
    print(f"Versão atual em build.gradle.kts: {current_version_in_file}")
    
    latest_tag = get_latest_tag()
    print(f"Tag Git mais recente: {latest_tag}")
    
    # Decide a versão base de partida
    if latest_tag:
        base_version = latest_tag
    elif current_version_in_file:
        base_version = current_version_in_file
    else:
        base_version = "1.0.0.0"
        
    version_parts = parse_version(base_version)
    print(f"Versão base interpretada: {version_parts}")
    
    commits = get_commits_since(latest_tag)
    print(f"Total de commits encontrados para análise: {len(commits)}")
    
    bump_type = determine_bump(commits)
    print(f"Tipo de incremento determinado: {bump_type}")
    
    major, minor, patch, revision = version_parts
    if bump_type == "MAJOR":
        new_version_parts = [major + 1, 0, 0, 0]
    elif bump_type == "MINOR":
        new_version_parts = [major, minor + 1, 0, 0]
    elif bump_type == "PATCH":
        new_version_parts = [major, minor, patch + 1, 0]
    else: # REVISION
        new_version_parts = [major, minor, patch, revision + 1]
        
    new_version = ".".join(map(str, new_version_parts))
    print(f"Nova versão calculada: {new_version}")
    
    # Atualiza o arquivo build.gradle.kts
    new_content = re.sub(r'version\s*=\s*"[^"]+"', f'version = "{new_version}"', content)
    with open(gradle_file, 'w', encoding='utf-8') as f:
        f.write(new_content)
    print(f"Arquivo build.gradle.kts atualizado com sucesso para versão: {new_version}")
    
    # Salva em um arquivo temporário para que o GitHub Actions possa ler
    with open('new_version.txt', 'w', encoding='utf-8') as f:
        f.write(new_version)

if __name__ == '__main__':
    main()
