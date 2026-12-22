# =============================================================================
# Inyector del mockup de la app — Aurora Ring
# Genera beta/mockup-app.html a partir de:
#   1. app/src/main/res/values{,-en}/strings.xml  (textos LITERALES ES/EN)
#   2. beta/mockup-menu.json       (estructura de secciones/filas)
#   3. beta/mockup-categories.json (categorías del hub)
#   4. beta/mockup-app.template.html (HTML/CSS/JS con marcadores)
#
# Uso:  powershell -File beta\inject-mockup.ps1
# =============================================================================
$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
if (-not (Test-Path (Join-Path $root "app"))) { $root = Get-Location }

function Extraer-Strings($fichero) {
    $xml = [IO.File]::ReadAllText($fichero)
    $h = [ordered]@{}
    foreach ($m in [regex]::Matches($xml, '<string name="([^"]+)">([\s\S]*?)</string>')) {
        $h[$m.Groups[1].Value] = [System.Net.WebUtility]::HtmlDecode($m.Groups[2].Value)
    }
    return $h
}

$es = Extraer-Strings (Join-Path $root "app/src/main/res/values/strings.xml")
$en = Extraer-Strings (Join-Path $root "app/src/main/res/values-en/strings.xml")

$jsonEs = ($es | ConvertTo-Json -Depth 2)
$jsonEn = ($en | ConvertTo-Json -Depth 2)

$template = [IO.File]::ReadAllText((Join-Path $root "beta/mockup-app.template.html"))

$menuPath = Join-Path $root "beta/mockup-menu.json"
$catPath  = Join-Path $root "beta/mockup-categories.json"
$sections = "[]"
$cats     = "[]"
if (Test-Path $menuPath) {
    $menuObj = [IO.File]::ReadAllText($menuPath) | ConvertFrom-Json
    if ($menuObj.sections) { $sections = ($menuObj.sections | ConvertTo-Json -Depth 20 -Compress) }
}
if (Test-Path $catPath) {
    $catObj = [IO.File]::ReadAllText($catPath) | ConvertFrom-Json
    if ($catObj.categories) { $cats = ($catObj.categories | ConvertTo-Json -Depth 20 -Compress) }
}

$out = $template.Replace("__STR_ES__", $jsonEs)
$out = $out.Replace("__STR_EN__", $jsonEn)
$out = $out.Replace("__SECTIONS__", $sections)
$out = $out.Replace("__CATEGORIES__", $cats)

$dest = Join-Path $root "beta/mockup-app.html"
[IO.File]::WriteAllText($dest, $out, (New-Object System.Text.UTF8Encoding($false)))

Write-Host ("mockup-app.html generado: {0} KB · strings ES={1} EN={2} · secciones={3} categorias={4}" -f `
    [math]::Round((Get-Item $dest).Length / 1KB), $es.Count, $en.Count, `
    ([regex]::Matches($sections, '"id"').Count), ([regex]::Matches($cats, '"titleKey"').Count))
