$repo = "C:\Users\User\Desktop\3rd Year\2nd Semester\PROG7314- Bruil Amber\PROG7312_Quickify_PART2"
cd $repo

# correct the API line
$p = (Resolve-Path "README.md")
$t = [System.IO.File]::ReadAllText($p)
$t = $t.Replace("**API:** ASP.NET Core, EF Core, hosted on Azure App Service.", "**API:** ASP.NET Core (.NET 10), EF Core 10, hosted on Azure App Service.")
[System.IO.File]::WriteAllText($p, $t, (New-Object System.Text.UTF8Encoding $false))

$ai = @'
# AI Usage Declaration

**Module:** PROG7314 / OPSC7312 — Portfolio of Evidence
**Project:** Quickify
**Team:** Kaveer Lala (ST10442012), Imraan Moolla (ST10447631), Takalani Nemuhuyuni (ST10440111)

## Summary

Generative AI assistants were used during development of this project. This document sets out where they were used, where they were not, and how the output was verified. Tools used: [FILL IN THE TOOL NAMES YOU ACTUALLY USED].

## Where AI was used

**Boilerplate and scaffolding.** Repetitive structural code — Retrofit interface declarations, DTO classes mirroring API contracts, Hilt module wiring, Room DAO method signatures and Android layout XML. These follow fixed patterns, and generating them saved time that went into the logic instead.

**Debugging.** Interpreting build failures, Gradle and KSP errors, Kotlin compilation messages and EF Core migration problems. Several specific issues were diagnosed this way, including a Gradle toolchain that had failed to extract, a layout file written into a Kotlin source path, and a loading overlay that was shown but never hidden.

**Code review.** Describing an approach and asking what would break. This produced two changes worth naming: recording who cancelled a request, so that a provider abandoning a job counts against their reliability while a customer changing their mind does not; and classifying HTTP failures in the offline sync worker as permanent or transient, so that a malformed request does not retry indefinitely.

**Documentation.** Drafting sections of this README and structuring the release notes.

**Tooling.** Azure CLI commands, keystore generation, Git operations and resolving a resource-provider registration problem on the Azure subscription.

## Where AI was not used

The application concept, the competitor research and the Part 1 design document are our own work. The architectural decisions — routing all client traffic through our own API, enforcing business rules server-side rather than in the app, staging location disclosure by job status, and deriving reliability tiers from measured behaviour rather than self-reported data — were made by the team and then implemented.

The custom requirements, their thresholds and their rules were specified by us in Part 1 and carried through unchanged.

## Verification

No generated code was committed without being read and understood. Everything was compiled locally and run against the live API before being pushed. Unit tests cover the reliability tier calculation, offline sync failure classification, notification routing, request mapping and onboarding validation, and both GitHub Actions workflows build and test the project on every push.

Where a suggestion conflicted with our design, our design was kept.
'@

[System.IO.File]::WriteAllText("$repo\AI-USAGE.md", $ai, (New-Object System.Text.UTF8Encoding $false))
"README corrected, AI-USAGE.md written"
