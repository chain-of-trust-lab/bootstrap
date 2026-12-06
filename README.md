# bootstrap

Sets up the issuer and the role credentials of the chain of trust in the master thesis "Enhancing Software Supply
Chain Security Through Verifiable Identity Chains and Impersonation Prevention" (TU Berlin).

It acts as the controller of every ACA-Py 1.6.2 agent through its admin API. It is idempotent: the private
infrastructure repository `network` runs a pinned release of it after every rebuild (`./create.sh 04.bootstrap`).

Related repositories: [project-controller](https://github.com/chain-of-trust-lab/project-controller), which registers
the roles this presents, and the [contexts](https://github.com/chain-of-trust-lab/contexts) of the role credential
([role/v1](https://chain-of-trust-lab.github.io/contexts/role/v1)).

## What it does

| Step | Class | Writes |
|---|---|---|
| Waits for the ledger and every agent | `steps/Startup` | |
| Registers the RoleCredential schema and its credential definition through the organization agent | `steps/LedgerSetup` | `ledger-ids.json` |
| Connects the organization to every other agent and issues each its role credential, as AnonCreds and as W3C JSON-LD (`ld_proof`, Ed25519Signature2018) | `steps/RoleIssuance` | `role-credentials.json` |
| Connects every agent that issues provenance credentials to the project agent | `steps/ProjectConnections` | `project-connections.json` |
| Answers project-controller's role requests (present-proof v2, DIF) for those agents | `steps/RoleRegistration` | |

Existing connections and credentials are reused, and an interrupted exchange is resumed. A connection the other agent
no longer knows (it was recreated with a new wallet) is removed and requested again.

| Agent | AnonCreds role | JSON-LD type |
|---|---|---|
| maintainer | Authorized Maintainer | Person |
| approver | Release Approver | Person |
| build | Builder | Stage |
| test | Tester | Stage |
| deliver | Publisher | Stage |
| deploy | Deploy Gate | Service |
| project | Release Custodian | Service |

## Usage

```shell
echo '{"organization": "<admin api key>", "maintainer": "...", ...}' |
  java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
```

Agent `<name>` is reached at `http://<name>.<domain>`. The admin API keys come on stdin, so they never show up in a
process list, and they are never printed. It needs Java 25 or later.

## Code

```
Main              entry point, and the steps in order
config/           Config: options and the keys from stdin
domain/           Did, Role (who holds which role), ActorType, Vocabulary (schema, contexts, proof type)
http/             RestClient (a JSON REST API), Response
acapy/            AgentAdmin (one admin API), Agents, Connector (DID exchange), CredentialExchange, dto/ (responses)
steps/            one singleton per step above, and Context (what the steps of one run share)
output/           one class per JSON file the bootstrap writes
support/          Json, Wait, Check (credential field checks), Fail (every failure message)
```

The steps talk to the agents only through `acapy`, and know nothing about terraform or the `network` repository.

## Build and test

```shell
./gradlew test       # unit tests, and the whole bootstrap against an in-process fake of the admin APIs
./gradlew fatJar     # build/libs/bootstrap.jar, with its dependencies inside
```

The jar is reproducible: the same commit gives the same bytes, so a release can be rebuilt and compared with its
`.sha256`.

## Release

Push a tag (`git tag v0.1.0 && git push origin v0.1.0`). The release workflow tests, builds and publishes
`bootstrap.jar` and `bootstrap.jar.sha256`. Then pin the version and sha256 in `network/04.bootstrap/release.env`.

## License

[Apache License 2.0](LICENSE)
