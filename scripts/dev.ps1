#Requires -Version 5.1
[CmdletBinding(SupportsShouldProcess)]
param([Parameter(Position=0)][string]$Action, [switch]$List, [switch]$Plan)
$ErrorActionPreference = 'Stop'
$entry = Join-Path $PSScriptRoot 'dev.mjs'
$cli = @()
if ($List) { $cli += '--list' }
if ($Action) { $cli += $Action }
if ($Plan -or $WhatIfPreference) { $cli += '--plan' }
if ($WhatIfPreference -and !$Action -and !$List) { $cli = @('dev', '--plan') }
& node $entry @cli
if ($LASTEXITCODE) { throw "开发命令失败 ($LASTEXITCODE)" }
