# bootstrap

bootstrap sets up the issuer and the role credentials of the chain of trust in the master thesis "Enhancing Software
Supply Chain Security Through Verifiable Identity Chains and Impersonation Prevention" at TU Berlin.

bootstrap is the controller of every ACA-Py 1.6.2 agent and drives each agent through its admin API. It is idempotent.
The private repository `network` runs a pinned release of it after every rebuild, with `./create.sh 04.bootstrap`.

Related repositories:

- [repository-controller](https://github.com/chain-of-trust-lab/repository-controller) registers the roles that
  bootstrap presents.
- [contexts](https://github.com/chain-of-trust-lab/contexts) publishes the context of the role credential,
  [role/v1](https://chain-of-trust-lab.github.io/contexts/role/v1).

## Usage

```shell
echo '{"organization": "<admin api key>", "repository.verified": "...", "build.verified": "...", ...}' |
  java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
```

bootstrap sets up the target apps with agents, app-verified and then app-peer, which the `TargetApp` enum lists. A
target app `<app>` has the label `<label>`, which is `<app>` without `app-`, and the repository
`https://github.com/chain-of-trust-lab/<app>`. app-baseline has no agents, so it is not listed.

The organization agent is shared, and each target app has seven agents of its own: `repository.<label>`,
`maintainer.<label>`, `gatekeeper.<label>`, `build.<label>`, `test.<label>`, `publish.<label>` and `deploy.<label>`.
The agent `<name>` is at `http://<name>.<domain>`, such as `http://build.verified.goyes.info`. bootstrap reads the admin
API keys from stdin, as a JSON object by agent name, so they never show up in a process list, and it never prints them.
It fails, naming the agent and its target app, when a key is missing, and ignores the keys of other agents. It needs
Java 25 or later.

## Setup

`Main` runs the setup as a pipeline of parts. Each part takes what the part before it returns. **CheckEnvironment** and
**PrepareLedger** run once; the other parts run once for each target app, so one target app is set up completely before the
next one starts. The parts reuse existing connections and credentials, and they resume an interrupted exchange. The calls
listed for each part are the [admin API methods](#admin-api).

The setup builds the Chain of Authority of each target app: every actor holds two role credentials for the same role, as
[who issues what](https://chain-of-trust-lab.github.io/contexts/role/v1.html#issuers) describes. The organization's
names no repository. The repository's names the repository as its scope. The repository agent holds its own Release
Custodian credential from the organization, which names the repository. The schema and the organization's credential
definition are shared; everything else is per target app, and an actor connects only to its own target app's
repository agent, never to another's.

1. **CheckEnvironment** waits until the ledger and every agent answer, then resolves the organization's public DID.
   It calls `LedgerAdmin.status()` and every agent's `server().status()` and `wallet().didPublic()`.
2. **PrepareLedger** registers the RoleCredential schema and the organization's credential definition through the
   organization agent, and writes `ledger-ids.json` with the organization's DID, without any target app yet.
   It calls the organization's `ledger().didVerkey`, `credentialDefinitions().created / get / post` and
   `schemas().created / get / post`.

   Then, for each target app:

3. **PrepareRepository** resolves the public DID of the target app's agents and registers the repository's
   credential definition on the same schema through its repository agent.
   It calls every agent's `wallet().didPublic()`, and the repository's `ledger().didVerkey` and
   `credentialDefinitions().created / get / post`.
4. **IssueOrganizationRoles** connects the organization to the repository agent and to every actor. It issues the repository
   agent its Release Custodian credential, with the target app's repository as its scope, then each actor its role
   credential without scope, as AnonCreds and as W3C JSON-LD.
   When an agent does not accept and store credentials by itself, the bootstrap acts as that agent's controller.
   It calls the organization's `connections().withTheirPublicDid / delete`, `didExchange().createRequest` and
   `issueCredential().records / sendOffer`. It calls the holder's `connections().get`, `credentials().get / w3c`,
   `server().statusConfig` and `issueCredential().records / sendRequest / store`.
5. **ConnectActorsToRepository** connects every actor to its own target app's repository agent.
   It calls the actor's `connections().withTheirPublicDid / delete` and `didExchange().createRequest`, and the
   repository agent's `connections().get`.
6. **IssueRepositoryRoles** issues each actor its second role credential from its target app's repository agent, with
   that repository's credential definition and the repository as its scope.
   It calls the same methods as IssueOrganizationRoles, with the repository agent as the issuer.
7. **RecordResults** writes the four files, with the target apps set up so far.
8. **RegisterRoles** answers the role request of its target app's repository-controller for every actor, with
   present-proof v2. Each of the request's two descriptors names an issuer, and gets the actor's credential from that
   issuer. It waits until the repository agent holds both.
   It calls the repository agent's `credentials().w3c`, and the actor's `credentials().w3c` and
   `presentProof().records / sendPresentation`.

| Agent | AnonCreds role | JSON-LD type | Role credentials |
|---|---|---|---|
| organization | Organization Issuer | | issues them |
| maintainer.`<label>` | Authorized Maintainer | Human | organization, repository |
| gatekeeper.`<label>` | Gatekeeper | Human | organization, repository |
| build.`<label>` | Builder | Service | organization, repository |
| test.`<label>` | Tester | Service | organization, repository |
| publish.`<label>` | Publisher | Service | organization, repository |
| deploy.`<label>` | Deployer | Service | organization, repository |
| repository.`<label>` | Release Custodian | Service | organization, with scope; issues the second ones |

### Output files

Each file groups its entries by target app under `target_apps`, keyed by `<app>` in the order of `TargetApp`, and
names the target app's repository URL in `repository`. Every `agent` is the agent's full name, such as
`build.verified`.

| File | Shared | Under `target_apps.<app>` |
|---|---|---|
| `ledger-ids.json` | `ledger_host`, `issuer_did`, `schema_id`, `cred_def_id` | `repository`, `repository_did`, `repository_cred_def_id` |
| `role-credentials.json` | `json_ld_context`, `json_ld_schema` | `repository`, `issuer_did` (the organization), `cred_def_id`, `credentials` |
| `repository-connections.json` | | `repository`, `repository_agent`, `repository_did`, `connections` |
| `repository-role-credentials.json` | `json_ld_context`, `json_ld_schema` | `repository`, `issuer_did` (the repository agent), `cred_def_id`, `credentials` |

```json
{
  "json_ld_context": "https://chain-of-trust-lab.github.io/contexts/role/v1.jsonld",
  "json_ld_schema": "https://chain-of-trust-lab.github.io/contexts/role/v1.schema.json",
  "target_apps": {
    "app-verified": {
      "repository": "https://github.com/chain-of-trust-lab/app-verified",
      "issuer_did": "<did>",
      "cred_def_id": "<id>",
      "credentials": [{"agent": "maintainer.verified", "did": "<did>", "connection_id": "<id>", "anoncreds": {}, "json_ld": {}}]
    },
    "app-peer": {}
  }
}
```

## Code

```
Main            entry point: the shared setup, then a pipeline per target app
config/         options and the keys from stdin
domain/         Role, ActorType, RoleCredential, TargetApp, Vocabulary
api/ledger/     LedgerAdmin
setup/          the setup parts, Context, Progress, Actor, TargetAppActors, and their helpers Connector,
                CredentialExchange, RoleCredentials, RoleDescriptor, RolePresentation
output/         one class per JSON file written
support/        Check, Fail (every failure message of bootstrap)
```

### Admin API

The calls to the agents go through `AgentAdmin` of
[acapy-client](https://github.com/chain-of-trust-lab/acapy-client), which lists every method and its endpoint. A failed
call throws its `AcaPyFail`. When a rebuild fixes the failure, bootstrap replaces it with a `Fail` that names the
rebuild.

`LedgerAdmin.status()` calls `GET /status` on the ledger's web server. The agents use the wallet type `askar`, so
bootstrap uses the legacy endpoints for schemas and credential definitions, not `/anoncreds/*`.

## Build and test

acapy-client comes from GitHub Packages, which needs a token even to read a public package. Put a personal access
token (classic) with the scope `read:packages` in `~/.gradle/gradle.properties` as `gpr.user` and `gpr.token`, or set
`GITHUB_ACTOR` and `GITHUB_TOKEN`.

```shell
./gradlew test       # unit tests, and the whole bootstrap against an in-process fake of the admin APIs
./gradlew fatJar     # build/libs/bootstrap.jar, reproducible: the same commit gives the same bytes
```

## Release

```shell
git tag vX.Y.Z && git push origin vX.Y.Z
```

The release workflow tests, builds and publishes `bootstrap.jar` and its `.sha256`. Then pin the version and the sha256
in `network/04.bootstrap/release.env`.

## License

[Apache License 2.0](LICENSE)
