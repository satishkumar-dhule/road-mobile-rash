using System;
using System.Collections.Generic;

namespace SignalTrap.Core
{
    /// <summary>
    /// Fixed-pool Police Interceptor Pursuit AI (capacity = 3, zero per-frame allocations).
    /// Scales active cruisers with Heat Level (1..3), handles Intercept -&gt; FlankAndBox -&gt; Wrecked/Evaded,
    /// and evaluates capture distance (&lt; 7m).
    /// </summary>
    public sealed class PoliceInterceptorPool
    {
        private readonly PoliceUnit[] _slots;
        private readonly bool[] _occupied;
        private readonly List<PoliceUnit> _snapshot;
        private int _nextId = 1001;
        private float _respawnCooldown;

        public int Capacity { get; }

        /// <summary>Zero-allocation live view updated in-place after every Reset/Step/Clear call.</summary>
        public IReadOnlyList<PoliceUnit> CurrentList => _snapshot;

        public int ActiveCount => _snapshot.Count;

        public PoliceInterceptorPool(int capacity = HighwayConstants.PolicePoolCapacity)
        {
            if (capacity <= 0) throw new ArgumentOutOfRangeException(nameof(capacity));
            Capacity = capacity;
            _slots = new PoliceUnit[capacity];
            _occupied = new bool[capacity];
            _snapshot = new List<PoliceUnit>(capacity);
        }

        public void ResetForRace()
        {
            for (int i = 0; i < Capacity; i++)
            {
                _slots[i] = default;
                _occupied[i] = false;
            }
            _snapshot.Clear();
            _nextId = 1001;
            _respawnCooldown = 0f;
        }

        public (bool anyWithinCapture, float closestDistM) StepAll(
            float dt,
            int heatLevel,
            float playerX,
            float playerZ,
            float playerSpeedMph,
            bool playerNitro,
            float playerLateralVel,
            Action<PoliceUnit>? onTakedown = null,
            Action<PoliceUnit, int, float>? onPlayerImpact = null,
            Action? onEvadedAll = null)
        {
            int targetCount = Math.Clamp(heatLevel, 0, Capacity);
            _respawnCooldown = MathF.Max(0f, _respawnCooldown - dt);

            int activePursuers = 0;
            for (int i = 0; i < Capacity; i++)
            {
                if (_occupied[i] && _slots[i].State != PolicePursuitState.Evaded)
                {
                    activePursuers++;
                }
            }

            // Spawn backup cruisers far enough out so GPS telegraphs them fairly before engagement
            if (targetCount > 0 && activePursuers < targetCount && _respawnCooldown <= 0f)
            {
                float[] lanes = HighwayConstants.LaneCentersNorm;
                for (int i = 0; i < Capacity; i++)
                {
                    if (_occupied[i] && _slots[i].State != PolicePursuitState.Evaded) continue;

                    float spawnLane = (i % 3) switch
                    {
                        0 => lanes[0],
                        1 => lanes[3],
                        _ => lanes[2]
                    };
                    bool spawnFromBehind = (i % 2) == 0;
                    float spawnDz = spawnFromBehind ? -(48f + i * 12f) : (105f + i * 20f);
                    float spawnSpeed = spawnFromBehind
                        ? MathF.Max(64f, playerSpeedMph + 24f)
                        : MathF.Max(42f, playerSpeedMph * 0.80f);

                    _slots[i] = new PoliceUnit(
                        id: _nextId++,
                        x: spawnLane,
                        z: playerZ + spawnDz,
                        speed: spawnSpeed,
                        hp: 100f,
                        maxHp: 100f,
                        state: PolicePursuitState.Intercept,
                        boxSide: (i % 2) == 0 ? -1 : 1,
                        flankTimer: 0.5f);
                    _occupied[i] = true;
                    _respawnCooldown = 2.1f;
                    break;
                }
            }

            // If Heat dropped to 0 while units were cruising, clear active units cleanly
            if (targetCount == 0 && activePursuers > 0)
            {
                bool clearedAny = false;
                for (int i = 0; i < Capacity; i++)
                {
                    if (!_occupied[i]) continue;
                    PoliceUnit u = _slots[i];
                    if (u.State != PolicePursuitState.Wrecked && u.State != PolicePursuitState.Evaded)
                    {
                        _slots[i] = default;
                        _occupied[i] = false;
                        clearedAny = true;
                    }
                }
                if (clearedAny)
                {
                    onEvadedAll?.Invoke();
                }
            }

            bool anyWithinCapture = false;
            float closestDistM = 999f;

            for (int i = 0; i < Capacity; i++)
            {
                if (!_occupied[i]) continue;
                PoliceUnit u = _slots[i];

                switch (u.State)
                {
                    case PolicePursuitState.Wrecked:
                    {
                        float rem = u.WreckTimer - dt;
                        if (rem <= 0f || (u.Z - playerZ) < -36f)
                        {
                            _slots[i] = default;
                            _occupied[i] = false;
                            continue;
                        }
                        float nextSpeed = MathF.Max(0f, u.Speed - 52f * dt);
                        float nextZ = u.Z + nextSpeed * HighwayConstants.MphToMs * dt;
                        float nextX = Math.Clamp(u.X + u.Vx * dt, -1.22f, 1.22f);
                        _slots[i] = u.With(
                            x: nextX,
                            z: nextZ,
                            speed: nextSpeed,
                            wreckTimer: rem,
                            spinAngle: u.SpinAngle + 420f * dt);
                        break;
                    }

                    case PolicePursuitState.Evaded:
                        _slots[i] = default;
                        _occupied[i] = false;
                        break;

                    case PolicePursuitState.Intercept:
                    case PolicePursuitState.FlankAndBox:
                    {
                        float dz = u.Z - playerZ;
                        float dx = u.X - playerX;
                        float latMeters = dx * HighwayConstants.RoadHalfWidth;
                        float distM = MathF.Sqrt(dz * dz + latMeters * latMeters);
                        if (distM < closestDistM) closestDistM = distM;

                        // Dropped far behind or ahead -> recycle slot
                        if (dz < -98f || dz > 230f)
                        {
                            _slots[i] = default;
                            _occupied[i] = false;
                            _respawnCooldown = MathF.Max(_respawnCooldown, 2.6f);
                            continue;
                        }

                        bool isLeadBoxer = i == 0 && targetCount >= 2;
                        PolicePursuitState nextState = MathF.Abs(dz) <= 18f
                            ? PolicePursuitState.FlankAndBox
                            : PolicePursuitState.Intercept;

                        float desiredDz;
                        if (nextState == PolicePursuitState.Intercept)
                        {
                            desiredDz = 4.5f;
                        }
                        else if (isLeadBoxer)
                        {
                            desiredDz = 5.8f;
                        }
                        else
                        {
                            desiredDz = u.BoxSide > 0 ? 2.2f : -2.2f;
                        }

                        float desiredX;
                        if (nextState == PolicePursuitState.Intercept)
                        {
                            desiredX = Math.Clamp(
                                playerX + u.BoxSide * 0.46f,
                                HighwayConstants.PlayerMinX,
                                HighwayConstants.PlayerMaxX);
                        }
                        else if (isLeadBoxer && dz > 3.5f)
                        {
                            desiredX = Math.Clamp(
                                playerX,
                                HighwayConstants.PlayerMinX,
                                HighwayConstants.PlayerMaxX);
                        }
                        else
                        {
                            desiredX = Math.Clamp(
                                playerX + u.BoxSide * 0.36f,
                                HighwayConstants.PlayerMinX,
                                HighwayConstants.PlayerMaxX);
                        }

                        float dzErr = Math.Clamp(desiredDz - dz, -35f, 35f);
                        float rubberBandMph = Math.Clamp(dzErr * 2.15f, -24f, 38f);
                        float maxCopSpeed = MathF.Min(163f, 118f + heatLevel * 15f);
                        float targetSpeed = (isLeadBoxer && nextState == PolicePursuitState.FlankAndBox && dz >= 3.5f && dz <= 8.5f && MathF.Abs(dx) < 0.28f)
                            ? Math.Clamp(playerSpeedMph - 9f, 12f, maxCopSpeed)
                            : Math.Clamp(playerSpeedMph + rubberBandMph, 14f, maxCopSpeed);

                        float steerRate = nextState == PolicePursuitState.FlankAndBox ? 2.1f : 1.7f;
                        float nextX = Math.Clamp(
                            u.X + (desiredX - u.X) * MathF.Min(1f, dt * steerRate),
                            HighwayConstants.PlayerMinX,
                            HighwayConstants.PlayerMaxX);
                        float nextSpeed = u.Speed + (targetSpeed - u.Speed) * MathF.Min(1f, dt * 4.2f);
                        float nextZ = u.Z + nextSpeed * HighwayConstants.MphToMs * dt;

                        if (distM < HighwayConstants.PoliceBustRangeM)
                        {
                            anyWithinCapture = true;
                        }

                        float newDz = nextZ - playerZ;
                        float newDx = MathF.Abs(nextX - playerX);
                        bool canCollide = u.FlankTimer <= 0f || playerNitro;
                        if (canCollide && newDz >= -4.3f && newDz <= 4.3f && newDx < 0.24f)
                        {
                            float sidePush = playerX >= nextX ? -1f : 1f;
                            bool highSpeedRam = playerNitro || playerSpeedMph >= 76f || MathF.Abs(playerLateralVel) > 0.65f;
                            float relSpd = MathF.Abs(playerSpeedMph - nextSpeed);
                            float ramDamage = playerNitro
                                ? 110f
                                : highSpeedRam
                                    ? 70f + relSpd * 0.9f
                                    : 36f + relSpd * 0.6f;

                            float nextHp = u.Hp - ramDamage;
                            if (nextHp <= 0f)
                            {
                                PoliceUnit wrecked = u.With(
                                    x: nextX,
                                    z: nextZ,
                                    vx: sidePush * 0.92f,
                                    speed: MathF.Max(18f, nextSpeed * 0.65f),
                                    hp: 0f,
                                    state: PolicePursuitState.Wrecked,
                                    wreckTimer: 2.0f,
                                    spinAngle: 8f);
                                _slots[i] = wrecked;
                                _respawnCooldown = 5.2f;
                                onTakedown?.Invoke(wrecked);
                                continue;
                            }
                            else
                            {
                                float bumpedX = Math.Clamp(
                                    nextX + sidePush * 0.30f,
                                    HighwayConstants.PlayerMinX,
                                    HighwayConstants.PlayerMaxX);
                                int selfDmg = playerNitro ? 0 : Math.Clamp(5 + (int)(relSpd * 0.18f), 4, 13);
                                PoliceUnit knocked = u.With(
                                    x: bumpedX,
                                    z: nextZ + (newDz >= 0f ? 1.6f : -1.6f),
                                    speed: MathF.Max(16f, nextSpeed * 0.84f),
                                    hp: nextHp,
                                    state: nextState,
                                    flankTimer: 0.95f);
                                _slots[i] = knocked;
                                onPlayerImpact?.Invoke(knocked, selfDmg, -sidePush);
                                continue;
                            }
                        }

                        _slots[i] = u.With(
                            x: nextX,
                            z: nextZ,
                            speed: nextSpeed,
                            state: nextState,
                            flankTimer: MathF.Max(0f, u.FlankTimer - dt));
                        break;
                    }
                }
            }

            RebuildSnapshot();
            return (anyWithinCapture, closestDistM);
        }

        public int CopySnapshot(List<PoliceUnit> destination)
        {
            if (destination == null) throw new ArgumentNullException(nameof(destination));
            destination.Clear();
            for (int i = 0; i < _snapshot.Count; i++)
            {
                destination.Add(_snapshot[i]);
            }
            return _snapshot.Count;
        }

        public int CopySnapshot(PoliceUnit[] destination)
        {
            if (destination == null) throw new ArgumentNullException(nameof(destination));
            int count = Math.Min(_snapshot.Count, destination.Length);
            for (int i = 0; i < count; i++)
            {
                destination[i] = _snapshot[i];
            }
            return count;
        }

        public int EvadeActiveUnits()
        {
            int cleared = 0;
            for (int i = 0; i < Capacity; i++)
            {
                if (!_occupied[i]) continue;
                PoliceUnit u = _slots[i];
                if (u.State != PolicePursuitState.Wrecked && u.State != PolicePursuitState.Evaded)
                {
                    _slots[i] = default;
                    _occupied[i] = false;
                    cleared++;
                }
            }
            _respawnCooldown = 4.5f;
            RebuildSnapshot();
            return cleared;
        }

        public void ForceClearNonWrecked()
        {
            for (int i = 0; i < Capacity; i++)
            {
                if (!_occupied[i]) continue;
                if (_slots[i].State != PolicePursuitState.Wrecked)
                {
                    _slots[i] = default;
                    _occupied[i] = false;
                }
            }
            RebuildSnapshot();
        }

        private void RebuildSnapshot()
        {
            _snapshot.Clear();
            for (int i = 0; i < Capacity; i++)
            {
                if (_occupied[i])
                {
                    _snapshot.Add(_slots[i]);
                }
            }
        }
    }
}
