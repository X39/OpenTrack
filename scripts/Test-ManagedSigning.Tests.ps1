$ErrorActionPreference = 'Stop'
$check = Join-Path $PSScriptRoot 'Test-ManagedKeyGeneration.ps1'
$fixture = Join-Path ([IO.Path]::GetTempPath()) ("opentrack-signing-test-" + [guid]::NewGuid())
$null = [IO.Directory]::CreateDirectory($fixture)
$key = Join-Path $fixture 'test.p12'
$credentials = Join-Path $fixture 'test.env'

function Assert-MissingFile([string]$expected) {
    try {
        $null = & $check -KeystorePath $key -CredentialsPath $credentials
    }
    catch {
        if ($_.Exception.Message.Contains($expected)) { return }
        throw
    }
    throw "Expected an incomplete signing directory to be rejected."
}

try {
    if (-not (& $check $key $credentials)) { throw "Fresh setup should generate a key." }
    [IO.File]::WriteAllText($credentials, 'fixture')
    Assert-MissingFile $key
    [IO.File]::WriteAllText($key, 'fixture')
    if (& $check $key $credentials) { throw "A complete pair should be reused." }
    [IO.File]::Delete($credentials)
    Assert-MissingFile $credentials
    Write-Output 'All four managed signing configurations passed.'
}
finally {
    [IO.File]::Delete($key)
    [IO.File]::Delete($credentials)
    [IO.Directory]::Delete($fixture)
}
