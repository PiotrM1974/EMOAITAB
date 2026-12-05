param([switch]$CheckOnly)
Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'
$script:adb = Join-Path $env:USERPROFILE 'Documents\ChatGPT\Gnomek\.tools\android-sdk\platform-tools\adb.exe'
if (!(Test-Path -LiteralPath $script:adb)) {
    $cmd = Get-Command adb.exe -ErrorAction SilentlyContinue
    if ($cmd) { $script:adb = $cmd.Source }
}
function Invoke-Adb([string]$Arguments) {
    $info = New-Object System.Diagnostics.ProcessStartInfo
    $info.FileName = $script:adb
    $info.Arguments = $Arguments
    $info.UseShellExecute = $false
    $info.CreateNoWindow = $true
    $info.RedirectStandardOutput = $true
    $info.RedirectStandardError = $true
    $proc = [System.Diagnostics.Process]::Start($info)
    try {
        $outputTask = $proc.StandardOutput.ReadToEndAsync()
        $errorTask = $proc.StandardError.ReadToEndAsync()
        if (!$proc.WaitForExit(15000)) { $proc.Kill(); throw 'ADB timeout' }
        $output = $outputTask.GetAwaiter().GetResult()
        $null = $errorTask.GetAwaiter().GetResult()
        if ($proc.ExitCode -ne 0) { throw 'ADB failed' }
        return $output.Trim()
    } finally { $proc.Dispose() }
}
if ($CheckOnly) {
    if (!(Test-Path -LiteralPath $script:adb)) { throw 'Brak ADB' }
    'Panel Windows: zależności dostępne.'
    exit 0
}
$form = New-Object Windows.Forms.Form
$form.Text = 'ISKRA — konfiguracja przez USB (poprawiony panel)'
$form.ClientSize = New-Object Drawing.Size(590,430)
$form.StartPosition = 'CenterScreen'
$form.Font = New-Object Drawing.Font('Segoe UI',11)
$form.BackColor = [Drawing.Color]::FromArgb(20,24,31)
$form.ForeColor = [Drawing.Color]::White
function Label([string]$Text,[int]$Y,[int]$Height=30) {
    $label = New-Object Windows.Forms.Label
    $label.Text = $Text; $label.Location = New-Object Drawing.Point(24,$Y)
    $label.Size = New-Object Drawing.Size(540,$Height)
    $form.Controls.Add($label)
    return $label
}
$null = Label 'Połącz tablet kablem USB i wybierz urządzenie.' 20
$devices = New-Object Windows.Forms.ComboBox
$devices.Location = New-Object Drawing.Point(24,56)
$devices.Size = New-Object Drawing.Size(340,32)
$devices.DropDownStyle = 'DropDownList'
$form.Controls.Add($devices)
$refresh = New-Object Windows.Forms.Button
$refresh.Text = 'Odśwież'; $refresh.Location = New-Object Drawing.Point(380,54); $refresh.Size = New-Object Drawing.Size(180,34)
$form.Controls.Add($refresh)
$open = New-Object Windows.Forms.Button
$open.Text = '1. Otwórz konfigurację na tablecie'
$open.Location = New-Object Drawing.Point(24,100); $open.Size = New-Object Drawing.Size(536,38)
$form.Controls.Add($open)
$codeLabel = Label 'Kod USB widoczny na tablecie:' 152
$codeLabel.Width = 310
$code = New-Object Windows.Forms.TextBox
$code.Location = New-Object Drawing.Point(350,150); $code.Size = New-Object Drawing.Size(210,30); $code.MaxLength=6
$form.Controls.Add($code)
$code.BringToFront()
$null = Label 'Klucz OpenAI API:' 198
$key = New-Object Windows.Forms.TextBox
$key.Location = New-Object Drawing.Point(24,230); $key.Size = New-Object Drawing.Size(536,30)
$key.UseSystemPasswordChar = $true; $key.MaxLength=512
$form.Controls.Add($key)
$send = New-Object Windows.Forms.Button
$send.Text = '2. Prześlij i zapisz na tablecie'
$send.Location = New-Object Drawing.Point(24,278); $send.Size = New-Object Drawing.Size(536,42)
$form.Controls.Add($send)
$status = Label 'Klucz nie będzie zapisywany na komputerze. Po przesłaniu wróć do ISKRY na tablecie. API jest rozliczane oddzielnie od ChatGPT.' 338 80
function Refresh-Devices {
    $devices.Items.Clear()
    try {
        $lines = (Invoke-Adb 'devices') -split "\r?\n"
        foreach ($line in $lines) {
            if ($line -match '^([A-Za-z0-9._:-]+)\s+device$') { $null=$devices.Items.Add($matches[1]) }
        }
        if ($devices.Items.Count -gt 0) { $devices.SelectedIndex=0 }
        else { $status.Text='Brak urządzeń. Podłącz USB i zaakceptuj debugowanie na tablecie.' }
    } catch { $status.Text='Nie można odczytać ADB. Sprawdź kabel i dostępność narzędzia.' }
}
$refresh.Add_Click({ Refresh-Devices })
$open.Add_Click({
    if (!$devices.SelectedItem) { $status.Text='Wybierz tablet.'; return }
    try {
        $serial=[string]$devices.SelectedItem
        $null=Invoke-Adb "-s $serial shell am force-stop pl.emoaitab.app"
        $null=Invoke-Adb "-s $serial shell am start -n pl.emoaitab.app/.MainActivity --ez usbConfiguration true"
        $status.Text='Wpisz kod z tabletu i klucz API, następnie kliknij Prześlij.'
    } catch { $status.Text='Nie można otworzyć ISKRY. Sprawdź połączenie USB.' }
})
$send.Add_Click({
    if (!$devices.SelectedItem -or $code.Text -notmatch '^\d{6}$') { $status.Text='Wybierz tablet i wpisz sześciocyfrowy kod.'; return }
    $secret=$key.Text.Trim()
    if (!$secret.StartsWith('sk-') -or $secret.Length -lt 24 -or $secret -match '\s') { $status.Text='Sprawdź format klucza API.'; return }
    $send.Enabled=$false
    $port=$null; $tcp=$null; $payload=$null
    try {
        $serial=[string]$devices.SelectedItem
        $port=Invoke-Adb "-s $serial forward tcp:0 tcp:18765"
        if ($port -notmatch '^\d+$') { throw 'Invalid forward' }
        $tcp=New-Object Net.Sockets.TcpClient
        $pending=$tcp.BeginConnect('127.0.0.1',[int]$port,$null,$null)
        if (!$pending.AsyncWaitHandle.WaitOne(5000)) { throw 'Connect timeout' }
        $tcp.EndConnect($pending)
        $stream=$tcp.GetStream(); $stream.ReadTimeout=7000; $stream.WriteTimeout=7000
        $json=@{code=$code.Text;apiKey=$secret} | ConvertTo-Json -Compress
        $payload=[Text.Encoding]::UTF8.GetBytes($json+[char]10)
        $stream.Write($payload,0,$payload.Length); $stream.Flush()
        $reader=New-Object IO.StreamReader($stream)
        if ($reader.ReadLine() -ne 'OK') { throw 'Rejected' }
        $status.Text='Klucz zapisany na tablecie. Kliknij na tablecie Wróć do ISKRY. Możesz odłączyć USB. Połączenie z OpenAI sprawdzisz pytaniem.'
        $key.Clear(); $code.Clear()
    } catch {
        $status.Text='Nie zapisano lub brak potwierdzenia. Sprawdź ekran tabletu, włącz odbiór ponownie i wpisz nowy kod.'
    } finally {
        if ($payload) { [Array]::Clear($payload,0,$payload.Length) }
        $secret=$null; $json=$null
        if ($tcp) { $tcp.Close() }
        if ($port -match '^\d+$') { try { $null=Invoke-Adb "-s $serial forward --remove tcp:$port" } catch {} }
        $send.Enabled=$true
    }
})
$form.Add_FormClosed({ $key.Clear(); $code.Clear() })
Refresh-Devices
[void]$form.ShowDialog()
$form.Dispose()
