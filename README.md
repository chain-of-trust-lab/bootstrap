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
echo '{"organization": "<admin api key>", "maintainer": "...", ...}' |
  java -jar bootstrap.jar --ledger-host <host[:port]> --agents-domain <domain> --output-dir <dir>
```

The agent `<name>` is at `http://<name>.<domain>`. bootstrap reads the admin API keys from stdin, so they never show up
in a process list, and it never prints them. It needs Java 25 or later.

## Setup

`Main` runs the setup as a pipeline of six parts. Each part takes what the part before it returns. The parts reuse
existing connections and credentials, and they resume an interrupted exchange. The calls listed for each part are the
[admin API methods](#admin-api).

The setup builds the Chain of Authority: every actor holds two role credentials for the same role, as
[who issues what](https://chain-of-trust-lab.github.io/contexts/role/v1.html#issuers) describes. The organization's names no repository. The repository's
names the repository as its scope. The repository agent holds its own Release Custodian credential from the
organization, which names the repository.

1. **Startup** waits until the ledger and every agent answer, then resolves each agent's role and public DID once.
   It calls `LedgerAdmin.status()` and every agent's `server().status()` and `wallet().didPublic()`.
2. **LedgerSetup** registers the RoleCredential schema and the organization's credential definition through the
   organization agent, and the repository's credential definition on the same schema through the repository agent. It
   reuses the ones on the current ledger and writes `ledger-ids.json`.
   It calls the organization's and the repository's `ledger().didVerkey` and `credentialDefinitions().created / get /
   post`, and the organization's `schemas().created / get / post`.
3. **RoleIssuance** connects the organization to the repository agent and to every actor. It issues the repository its
   Release Custodian credential, then each actor its role credential without scope, as AnonCreds and as W3C JSON-LD.
   When an agent does not accept and store credentials by itself, the bootstrap acts as that agent's controller. It
   writes `role-credentials.json`.
   It calls the organization's `connections().get / delete`, `didExchange().createRequest` and
   `issueCredential().records / sendOffer`. It calls the holder's `connections().get`, `credentials().get / w3c`,
   `server().statusConfig` and `issueCredential().records / sendRequest / store`.
4. **RepositoryConnections** connects every actor to the repository agent. It writes `repository-connections.json`.
   It calls the actor's `connections().get / delete` and `didExchange().createRequest`, and the repository agent's
   `connections().get`.
5. **RepositoryIssuance** issues each actor its second role credential from the repository agent, with the
   repository's credential definition and the repository as its scope. It writes `repository-role-credentials.json`.
   It calls the same methods as RoleIssuance, with the repository agent as the issuer.
6. **RoleRegistration** answers repository-controller's role request for every actor, with present-proof v2. Each of
   the request's two descriptors names an issuer, and gets the actor's credential from that issuer. It waits until the
   repository agent holds both.
   It calls the repository agent's `credentials().w3c`, and the actor's `credentials().w3c` and
   `presentProof().records / sendPresentation`.

| Agent | AnonCreds role | JSON-LD type | Role credentials |
|---|---|---|---|
| organization | Organization Issuer | | issues them |
| maintainer | Authorized Maintainer | Human | organization, repository |
| gatekeeper | Gatekeeper | Human | organization, repository |
| build | Builder | Service | organization, repository |
| test | Tester | Service | organization, repository |
| publish | Publisher | Service | organization, repository |
| deploy | Deployer | Service | organization, repository |
| repository | Release Custodian | Service | organization, with scope; issues the second ones |

## Code

```
Main            entry point: the setup as a pipeline
config/         options and the keys from stdin
domain/         Did, Role, ActorType, RoleCredential, Vocabulary
api/http/       RestClient, Query, Response: used only by the admin clients
api/ledger/     LedgerAdmin
api/acapy/      AgentAdmin and its endpoint groups (admin/), the records ACA-Py answers with (dto/)
setup/          the setup parts, Context, Progress, Actors, and their helpers Connector, CredentialExchange,
                RoleCredentials, RolePresentation
output/         one class per JSON file written
support/        Json, Wait, Check, Fail (every failure message)
```

### Admin API

`AgentAdmin` has one group per path prefix and one method per endpoint. A method is named after the rest of its path.
When the path has no name of its own, the method is named after the HTTP method. No other code writes a path.

| Group | Method | Endpoint |
|---|---|---|
| `server()` | `status()` | `GET /status` |
| | `statusConfig()` | `GET /status/config` |
| `wallet()` | `didPublic()` | `GET /wallet/did/public` |
| `ledger()` | `didVerkey(did)` | `GET /ledger/did-verkey` |
| `schemas()` | `post(name, version, attributes)` | `POST /schemas` |
| | `created(issuerDid, name, version)` | `GET /schemas/created` |
| | `get(schemaId)` | `GET /schemas/{id}` |
| `credentialDefinitions()` | `post(schemaId, tag, supportRevocation)` | `POST /credential-definitions` |
| | `created(schemaId, issuerDid)` | `GET /credential-definitions/created` |
| | `get(credDefId)` | `GET /credential-definitions/{id}` |
| `connections()` | `get()`, `get(theirPublicDid)` | `GET /connections` |
| | `delete(connectionId)` | `DELETE /connections/{id}` |
| `didExchange()` | `createRequest(theirPublicDid, alias)` | `POST /didexchange/create-request` |
| `issueCredential()` | `sendOffer(offer)` | `POST /issue-credential-2.0/send-offer` |
| | `records(connectionId, role, threadId)` | `GET /issue-credential-2.0/records` |
| | `sendRequest(credExId)` | `POST /issue-credential-2.0/records/{id}/send-request` |
| | `store(credExId)` | `POST /issue-credential-2.0/records/{id}/store` |
| `presentProof()` | `records(role, connectionId, state)` | `GET /present-proof-2.0/records` |
| | `sendPresentation(presExId, presentation)` | `POST /present-proof-2.0/records/{id}/send-presentation` |
| `credentials()` | `get(wql)` | `GET /credentials` |
| | `w3c(subjectIds)` | `POST /credentials/w3c` |

`LedgerAdmin.status()` calls `GET /status` on the ledger's web server. The agents use the wallet type `askar`, so
bootstrap uses the legacy endpoints for schemas and credential definitions, not `/anoncreds/*`.

## Build and test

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
