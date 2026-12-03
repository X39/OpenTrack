param(
    [Parameter(Mandatory = $true)][string]$KeystorePath,
    [Parameter(Mandatory = $true)][string]$CredentialsPath
)

$hasKey = Test-Path -LiteralPath $KeystorePath -PathType Leaf
$hasCredentials = Test-Path -LiteralPath $CredentialsPath -PathType Leaf
if ($hasKey -ne $hasCredentials) {
    $missing = if ($hasKey) { $CredentialsPath } else { $KeystorePath }
    throw "Managed signing material is incomplete. Restore the missing file from backup: $missing"
}
return -not $hasKey
