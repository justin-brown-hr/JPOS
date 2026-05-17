# jPOS Switch - JPTS/JCard Implementation

A transaction switch and card manager built on jPOS EE.
Covers both **acquiring** (transaction routing) and **issuing** (card management) sides.

---

## Project Structure

```
jpos-switch/
├── modules/
│   ├── common/              # Shared constants, utilities
│   ├── txn-switch/          # JPTS-like transaction switch
│   │   ├── participants/    # TransactionManager pipeline steps
│   │   └── routing/         # BIN-based routing table
│   ├── card-manager/        # JCard-like card lifecycle
│   │   ├── model/           # Card entity
│   │   ├── service/         # CardService (issue, block, PIN)
│   │   └── participants/    # CardLookup participant
│   └── hsm-integration/     # Thales PayShield 9k integration
│       └── VerifyPIN.java   # HSM PIN verification participant
└── deploy/
    ├── cfg/                 # Q2 deploy descriptors (XML)
    │   ├── 00_logger.xml    # Logger (loaded first)
    │   ├── 10_channel_acquirer.xml  # Incoming ISO channel
    │   ├── 20_txnmgr.xml   # TransactionManager pipeline
    │   ├── 30_hsm_payshield.xml     # HSM connection
    │   └── 40_sysmon.xml   # System monitor
    ├── bin/
    │   └── start.sh         # Startup script
    └── log/                 # Runtime logs
```

---

## Prerequisites

- Java 11+
- Gradle 7+

```bash
sudo apt install openjdk-17-jdk
sudo apt install gradle
```

---

## Build

```bash
cd jpos-switch
gradle build
```

---

## Transaction Pipeline (JPTS-like)

Every incoming ISO 8583 message flows through this chain:

```
Incoming ISO Message
        │
        ▼
[1] PrepareContext     → Validate mandatory fields (PAN, proc code, amount)
        │
        ▼
[2] CardLookup         → Fetch card from JCard database, check status/expiry
        │
        ▼
[3] VerifyPIN          → Send PIN block to Thales PayShield 9k via SMAdapter
        │
        ▼
[4] Authorize          → Apply stand-in rules, set response code + auth ID
        │
        ▼
[5] SendResponse       → Route response back to acquirer channel
```

Each participant implements `TransactionParticipant`:
- `prepare()` → do the work, return `PREPARED` or `ABORTED`
- `commit()` → finalize (called if all participants prepared)
- `abort()` → rollback (called if any participant aborted)

---

## Key Configuration Files

| File | Purpose |
|------|---------|
| `00_logger.xml` | Central logger with daily rotation |
| `10_channel_acquirer.xml` | Listens on port 10000 for ISO messages |
| `20_txnmgr.xml` | Defines the participant pipeline |
| `30_hsm_payshield.xml` | Thales PayShield 9k connection |
| `40_sysmon.xml` | Health monitoring every 60s |

---

## HSM Integration (Thales PayShield 9000)

Update `30_hsm_payshield.xml` with your HSM's IP and port:

```xml
<property name="host" value="0.0.0.0"/>
<property name="port" value="1500"/>
```

The `VerifyPIN` participant uses jPOS `SMAdapter` interface — this abstracts
the vendor so the same code works with PayShield 9k, 10k, or software HSM.

---

## Hot-Swap (Zero-Downtime Config Changes)

jPOS Q2 supports hot-swap: drop a new XML file into `deploy/cfg/` and it
reloads automatically without restarting the JVM. This is how JPTS handles
production routing table updates.

---

## Issuing vs Acquiring

| Side | Module | Key Class |
|------|--------|-----------|
| **Acquiring** | txn-switch | `TransactionManager` pipeline |
| **Issuing** | card-manager | `CardService`, `CardLookup` |
| **Both** | hsm-integration | `VerifyPIN` (HSM bridge) |
