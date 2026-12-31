using System;
using System.Collections.Generic;

namespace SignalTrap.Core
{
    /// <summary>
    /// Fixed-capacity, zero-GC Traffic Car pool &amp; Petty Blocker AI coordinator.
    /// Guarantees spacious open-highway traffic immediately on frame 1 and recycles distant cars ahead.
    /// </summary>
    public sealed class TrafficCarPool
    {
        public static readonly RgbaColor[] StylizedCarPalette =
        {
            RgbaColor.FromHex(0xFF4B9699u), // Dusty Coastal Teal
            RgbaColor.FromHex(0xFFB8453Eu), // Terracotta Red
            RgbaColor.FromHex(0xFFDCA043u), // Mustard Ochre
            RgbaColor.FromHex(0xFFE8E6DEu), // Porcelain Cream
            RgbaColor.FromHex(0xFF4A74A1u), // Vintage Steel Blue
            RgbaColor.FromHex(0xFF68A885u), // Sage Mint
            RgbaColor.FromHex(0xFFC4734Cu), // Warm Clay
            RgbaColor.FromHex(0xFF687A96u)  // Slate Blue-Gray
        };

        private const float RecycleBehindM = 22f;
        private const float MinHeadwayM = 54f;
        private const float OvertakeTriggerM = 46f;

        private static readonly TrafficKind[] HighwayTrafficRotation =
        {
            TrafficKind.Sedan,
            TrafficKind.Sports,
            TrafficKind.Suv,
            TrafficKind.HeavyTruck,
            TrafficKind.Pickup,
            TrafficKind.Muscle,
            TrafficKind.Taxi,
            TrafficKind.Van,
            TrafficKind.HeavyTruck
        };

        private readonly struct InitialVehicleSpec
        {
            public readonly float X;
            public readonly float Z;
            public readonly float Speed;
            public readonly TrafficKind Kind;
            public readonly bool IsRival;

            public InitialVehicleSpec(float x, float z, float speed, TrafficKind kind, bool isRival = false)
            {
                X = x;
                Z = z;
                Speed = speed;
                Kind = kind;
                IsRival = isRival;
            }
        }

        private readonly TrafficCar[] _slots;
        private readonly bool[] _occupied;
        private readonly float[] _laneTargets;
        private readonly List<TrafficCar> _snapshot;
        private readonly Random _rng;
        private int _nextId = 1;
        private float _rivalClearGraceTimer;

        public int Capacity { get; }

        /// <summary>Zero-allocation live view updated in-place after every Reset/Lock/Step call.</summary>
        public IReadOnlyList<TrafficCar> CurrentList => _snapshot;

        public int ActiveCount => _snapshot.Count;

        public TrafficCarPool(int capacity = HighwayConstants.TrafficPoolCapacity)
            : this(capacity, null)
        {
        }

        public TrafficCarPool(int capacity, int? seed)
        {
            if (capacity <= 0) throw new ArgumentOutOfRangeException(nameof(capacity));
            Capacity = capacity;
            _slots = new TrafficCar[capacity];
            _occupied = new bool[capacity];
            _laneTargets = new float[capacity];
            _snapshot = new List<TrafficCar>(capacity);
            _rng = seed.HasValue ? new Random(seed.Value) : new Random();
        }

        public TrafficCarPool(int capacity, Random rng)
        {
            if (capacity <= 0) throw new ArgumentOutOfRangeException(nameof(capacity));
            Capacity = capacity;
            _slots = new TrafficCar[capacity];
            _occupied = new bool[capacity];
            _laneTargets = new float[capacity];
            _snapshot = new List<TrafficCar>(capacity);
            _rng = rng ?? throw new ArgumentNullException(nameof(rng));
        }

        public void ResetForRace(TrackDefDto track, RashDifficulty diff)
        {
            if (track == null) throw new ArgumentNullException(nameof(track));
            ResetForRace(track.isLeftHandTraffic, diff);
        }

        public void ResetForRace(bool isLeftHandTraffic, RashDifficulty diff)
        {
            for (int i = 0; i < Capacity; i++)
            {
                _slots[i] = default;
                _occupied[i] = false;
                _laneTargets[i] = 0f;
            }
            _snapshot.Clear();
            _nextId = 1;
            _rivalClearGraceTimer = 0f;

            float[] lanes = HighwayConstants.LaneCentersNorm;
            float rightOuter = isLeftHandTraffic ? lanes[0] : lanes[3];
            float innerRight = isLeftHandTraffic ? lanes[1] : lanes[2];
            float innerLeft = isLeftHandTraffic ? lanes[2] : lanes[1];
            float leftOuter = isLeftHandTraffic ? lanes[3] : lanes[0];

            InitialVehicleSpec[] initialSpecs =
            {
                new InitialVehicleSpec(rightOuter, 8f, BaseSpeedForKind(TrafficKind.Muscle, 0), TrafficKind.Muscle, isRival: true),
                new InitialVehicleSpec(innerLeft, 21f, BaseSpeedForKind(TrafficKind.Suv, 1), TrafficKind.Suv),
                new InitialVehicleSpec(rightOuter, 52f, BaseSpeedForKind(TrafficKind.Pickup, 2), TrafficKind.Pickup),
                new InitialVehicleSpec(leftOuter, 82f, BaseSpeedForKind(TrafficKind.Taxi, 3), TrafficKind.Taxi),
                new InitialVehicleSpec(rightOuter, 112f, BaseSpeedForKind(TrafficKind.HeavyTruck, 4), TrafficKind.HeavyTruck),
                new InitialVehicleSpec(innerRight, 138f, BaseSpeedForKind(TrafficKind.Van, 5), TrafficKind.Van)
            };

            for (int idx = 0; idx < initialSpecs.Length && idx < Capacity; idx++)
            {
                InitialVehicleSpec spec = initialSpecs[idx];
                _slots[idx] = new TrafficCar(
                    id: _nextId++,
                    x: spec.X,
                    z: spec.Z,
                    speed: spec.Speed,
                    oncoming: false,
                    kind: spec.Kind,
                    color: PickVehicleColor(spec.Kind, idx),
                    branch: RouteBranch.Main,
                    reactionDelay: spec.IsRival ? 0.30f : 0f,
                    aiState: PettyAiState.Cruising,
                    isRival: spec.IsRival);
                _occupied[idx] = true;
                _laneTargets[idx] = spec.X;
            }

            float trafficMult = MathF.Min(1.0f, diff.GetStats().TrafficMult);
            int minInitial = Math.Min(initialSpecs.Length, Capacity);
            int targetCount = Math.Clamp((int)(7f * trafficMult), minInitial, Capacity);

            for (int idx = initialSpecs.Length; idx < targetCount; idx++)
            {
                TrafficKind rawKind = idx == initialSpecs.Length
                    ? TrafficKind.HeavyTruck
                    : HighwayTrafficRotation[(idx * 3 + 1) % HighwayTrafficRotation.Length];

                float laneX = rawKind switch
                {
                    TrafficKind.HeavyTruck => (idx % 2 == 0) ? rightOuter : innerRight,
                    TrafficKind.Van => innerRight,
                    _ => lanes[(idx * 3) % lanes.Length]
                };

                float zPos = 192f + (idx - initialSpecs.Length) * 64f;
                _slots[idx] = new TrafficCar(
                    id: _nextId++,
                    x: laneX,
                    z: zPos,
                    speed: BaseSpeedForKind(rawKind, idx),
                    oncoming: false,
                    kind: rawKind,
                    color: PickVehicleColor(rawKind, idx),
                    branch: RouteBranch.Main,
                    reactionDelay: 0f,
                    aiState: PettyAiState.Cruising,
                    isRival: false);
                _occupied[idx] = true;
                _laneTargets[idx] = laneX;
            }

            RebuildSnapshot();
        }

        /// <summary>
        /// Locks the closest adjacent-lane vehicle into Signal Trap's blocker reaction
        /// when the player actively flips a turn signal beside that car.
        /// </summary>
        public bool LockClosestAdjacentBlockerNow(
            float playerX,
            float playerZ,
            float playerSpeedMph,
            SignalDirection dir,
            Action<TrafficCar>? onEngaged = null)
        {
            if (dir == SignalDirection.None) return false;

            int bestIdx = -1;
            float bestDist = float.MaxValue;

            for (int i = 0; i < Capacity; i++)
            {
                if (!_occupied[i]) continue;
                TrafficCar car = _slots[i];
                if (car.Oncoming
                    || car.Kind == TrafficKind.HeavyTruck
                    || car.AiState == PettyAiState.Wrecked
                    || car.AiState == PettyAiState.Baited)
                {
                    continue;
                }

                float dx = car.X - playerX;
                bool inTargetLane = dir switch
                {
                    SignalDirection.Left => dx < -0.05f && dx > -0.98f,
                    SignalDirection.Right => dx > 0.05f && dx < 0.98f,
                    _ => false
                };
                if (!inTargetLane) continue;

                float dz = car.Z - playerZ;
                if (dz < -14f || dz > 36f) continue;

                float rivalBias = car.IsRival ? -24f : 0f;
                float score = MathF.Abs(dz) + MathF.Abs(dx) * 8f + rivalBias;
                if (score < bestDist)
                {
                    bestDist = score;
                    bestIdx = i;
                }
            }

            if (bestIdx < 0) return false;
            TrafficCar target = _slots[bestIdx];
            if (target.AiState == PettyAiState.SpeedMatchBlock) return true;

            float tDz = target.Z - playerZ;
            float tDx = target.X - playerX;
            TrafficCar locked = target.With(
                aiState: PettyAiState.SpeedMatchBlock,
                pettyTimer: 4.6f,
                targetOffsetZ: Math.Clamp(tDz, 2.0f, 8.0f),
                reactionDelay: 0.30f,
                pettyEngagedOnce: true,
                speed: MathF.Max(6f, playerSpeedMph),
                blinkerDir: tDx > 0f ? SignalDirection.Left : SignalDirection.Right);

            _slots[bestIdx] = locked;
            RebuildSnapshot();
            onEngaged?.Invoke(locked);
            return true;
        }

        public int StepAll(
            float dt,
            float playerX,
            float playerZ,
            float playerSpeedMph,
            bool playerBraking,
            SignalDirection playerSignal,
            bool signalJustCancelled,
            TrackDefDto track,
            SignalTrapConfig config,
            ExitObjective? exitObjective = null,
            float playerY = 0f,
            Action<TrafficCar>? onVaultOver = null,
            Action<TrafficCar>? onEngaged = null,
            Action<TrafficCar>? onBaited = null,
            Action<TrafficCar, float>? onCollision = null,
            Action<TrafficCar>? onNearMiss = null)
        {
            if (track == null) throw new ArgumentNullException(nameof(track));
            return StepAll(
                dt, playerX, playerZ, playerSpeedMph, playerBraking,
                playerSignal, signalJustCancelled, track.isLeftHandTraffic,
                config, exitObjective, playerY,
                onVaultOver, onEngaged, onBaited, onCollision, onNearMiss);
        }

        public int StepAll(
            float dt,
            float playerX,
            float playerZ,
            float playerSpeedMph,
            bool playerBraking,
            SignalDirection playerSignal,
            bool signalJustCancelled,
            bool isLeftHandTraffic,
            SignalTrapConfig config,
            ExitObjective? exitObjective = null,
            float playerY = 0f,
            Action<TrafficCar>? onVaultOver = null,
            Action<TrafficCar>? onEngaged = null,
            Action<TrafficCar>? onBaited = null,
            Action<TrafficCar, float>? onCollision = null,
            Action<TrafficCar>? onNearMiss = null)
        {
            _ = exitObjective;
            int activeBlockers = 0;
            float[] allLanes = HighwayConstants.LaneCentersNorm;
            _rivalClearGraceTimer = MathF.Max(0f, _rivalClearGraceTimer - dt);

            for (int i = 0; i < Capacity; i++)
            {
                if (!_occupied[i]) continue;
                TrafficCar raw = _slots[i];
                float dz = raw.Z - playerZ;

                if (dz < -RecycleBehindM || dz > 420f)
                {
                    TrafficCar recycled = RecycleAhead(raw, playerZ, allLanes, isLeftHandTraffic);
                    _slots[i] = recycled;
                    _laneTargets[i] = recycled.X;
                    continue;
                }

                float steppedX = raw.X;
                float desiredSpeed = raw.Speed;
                SignalDirection blinkerDir = raw.BlinkerDir;

                if (raw.AiState == PettyAiState.Cruising)
                {
                    float naturalCruise = BaseSpeedForKind(raw.Kind, raw.Id);
                    ComputeAutonomousTrafficSteerAndSpeed(
                        i,
                        raw,
                        naturalCruise,
                        allLanes,
                        isLeftHandTraffic,
                        out float targetLane,
                        out float headwaySpeed);

                    _laneTargets[i] = targetLane;
                    float latDiff = targetLane - raw.X;
                    if (MathF.Abs(latDiff) > 0.02f)
                    {
                        float steerRate = raw.Kind == TrafficKind.HeavyTruck ? 1.0f : 1.85f;
                        steppedX = raw.X + Math.Clamp(latDiff, -steerRate * dt, steerRate * dt);
                        blinkerDir = latDiff > 0f ? SignalDirection.Right : SignalDirection.Left;
                    }
                    else
                    {
                        blinkerDir = SignalDirection.None;
                    }
                    desiredSpeed = raw.Speed + (headwaySpeed - raw.Speed) * MathF.Min(1f, dt * 2.6f);
                }

                TrafficCar preStepped = (desiredSpeed != raw.Speed || steppedX != raw.X || blinkerDir != raw.BlinkerDir)
                    ? raw.With(x: steppedX, speed: desiredSpeed, blinkerDir: blinkerDir)
                    : raw;

                TrafficCar car = SignalTrapAiEngine.StepTrafficCarCore(
                    preStepped,
                    dt,
                    playerX,
                    playerZ,
                    playerSpeedMph,
                    playerBraking,
                    playerSignal,
                    signalJustCancelled,
                    config,
                    out bool engaged,
                    out bool baited);

                if (engaged) onEngaged?.Invoke(car);
                if (baited)
                {
                    if (car.IsRival) _rivalClearGraceTimer = 2.6f;
                    onBaited?.Invoke(car);
                }

                if (car.AiState == PettyAiState.SpeedMatchBlock)
                {
                    activeBlockers++;
                }

                float newZ = car.Z + car.Speed * HighwayConstants.MphToMs * dt;
                float dx = MathF.Abs(playerX - car.X);

                bool isTruck = car.Kind == TrafficKind.HeavyTruck;
                float colBackM = isTruck ? -6.0f : -4.4f;
                float colFrontM = isTruck ? 5.8f : 4.4f;
                float colHalfW = isTruck ? 0.27f : 0.24f;

                if (dz >= colBackM && dz <= colFrontM && dx < colHalfW && car.AiState != PettyAiState.Wrecked)
                {
                    float clearanceHeight = car.Kind switch
                    {
                        TrafficKind.HeavyTruck => 2.75f,
                        TrafficKind.Van => 1.98f,
                        TrafficKind.Suv => 1.65f,
                        TrafficKind.Pickup => 1.65f,
                        _ => 1.30f
                    };

                    if (playerY >= clearanceHeight)
                    {
                        if (!car.NearMissed)
                        {
                            _slots[i] = car.With(z: newZ, nearMissed: true);
                            onVaultOver?.Invoke(car);
                            continue;
                        }
                    }
                    else
                    {
                        float pushSide = playerX >= car.X ? 1f : -1f;
                        TrafficCar wrecked = car.With(z: newZ, aiState: PettyAiState.Wrecked);
                        if (wrecked.IsRival) _rivalClearGraceTimer = 3.2f;
                        _slots[i] = wrecked;
                        onCollision?.Invoke(wrecked, pushSide);
                        continue;
                    }
                }

                bool nearMissed = car.NearMissed;
                float nearMissOuter = isTruck ? 0.54f : 0.48f;
                if (!nearMissed && dz < -1.5f && dz > -12f && dx >= colHalfW && dx <= nearMissOuter && playerSpeedMph > 60f)
                {
                    nearMissed = true;
                    onNearMiss?.Invoke(car);
                }

                _slots[i] = car.With(z: newZ, nearMissed: nearMissed);
            }

            RebuildSnapshot();
            return activeBlockers;
        }

        public int CopySnapshot(List<TrafficCar> destination)
        {
            if (destination == null) throw new ArgumentNullException(nameof(destination));
            destination.Clear();
            for (int i = 0; i < _snapshot.Count; i++)
            {
                destination.Add(_snapshot[i]);
            }
            return _snapshot.Count;
        }

        public int CopySnapshot(TrafficCar[] destination)
        {
            if (destination == null) throw new ArgumentNullException(nameof(destination));
            int count = Math.Min(_snapshot.Count, destination.Length);
            for (int i = 0; i < count; i++)
            {
                destination[i] = _snapshot[i];
            }
            return count;
        }

        private void ComputeAutonomousTrafficSteerAndSpeed(
            int slotIdx,
            TrafficCar car,
            float naturalCruise,
            float[] allLanes,
            bool isLeftHandTraffic,
            out float desiredLaneX,
            out float targetSpeed)
        {
            int currentLaneIdx = HighwayConstants.NearestLaneIndex(car.X);
            desiredLaneX = _laneTargets[slotIdx] != 0f ? _laneTargets[slotIdx] : allLanes[currentLaneIdx];
            float blockedGap = float.MaxValue;
            float blockingSpeed = naturalCruise;

            for (int j = 0; j < Capacity; j++)
            {
                if (j == slotIdx || !_occupied[j]) continue;
                TrafficCar other = _slots[j];
                if (other.AiState == PettyAiState.Wrecked) continue;
                if (MathF.Abs(other.X - desiredLaneX) > 0.24f) continue;

                float gap = other.Z - car.Z;
                if (gap >= 2f && gap <= MinHeadwayM && other.Speed < naturalCruise && gap < blockedGap)
                {
                    blockedGap = gap;
                    blockingSpeed = other.Speed;
                }
            }

            // Count distinct other lanes already occupied near this car's longitudinal band (anti-wall fairness)
            int bandOccupiedMask = 1 << currentLaneIdx;
            int bandOtherLanes = 0;
            float otherAvgZ = 0f;

            for (int j = 0; j < Capacity; j++)
            {
                if (j == slotIdx || !_occupied[j]) continue;
                TrafficCar other = _slots[j];
                if (other.AiState == PettyAiState.Wrecked) continue;
                if (MathF.Abs(other.Z - car.Z) < 30f)
                {
                    int oLane = HighwayConstants.NearestLaneIndex(other.X);
                    int bit = 1 << oLane;
                    if ((bandOccupiedMask & bit) == 0)
                    {
                        bandOccupiedMask |= bit;
                        bandOtherLanes++;
                        otherAvgZ += other.Z;
                    }
                }
            }

            // Try autonomous lane-change overtake if closing in on a slower car and band won't wall off
            if (blockedGap < OvertakeTriggerM && car.Kind != TrafficKind.HeavyTruck && bandOtherLanes < 2)
            {
                int firstOffset = (car.Id % 2) == 0 ? -1 : 1;
                int secondOffset = -firstOffset;

                for (int attempt = 0; attempt < 2; attempt++)
                {
                    int adjIdx = currentLaneIdx + (attempt == 0 ? firstOffset : secondOffset);
                    if (adjIdx < 0 || adjIdx >= allLanes.Length) continue;

                    bool isFastLane = isLeftHandTraffic ? adjIdx >= 2 : adjIdx <= 1;
                    if (car.Kind == TrafficKind.Van && isFastLane) continue;

                    float candX = allLanes[adjIdx];
                    bool laneClear = true;
                    for (int j = 0; j < Capacity; j++)
                    {
                        if (j == slotIdx || !_occupied[j]) continue;
                        TrafficCar other = _slots[j];
                        if (MathF.Abs(other.X - candX) < 0.26f && MathF.Abs(other.Z - car.Z) < 34f)
                        {
                            laneClear = false;
                            break;
                        }
                    }

                    if (laneClear)
                    {
                        desiredLaneX = candX;
                        targetSpeed = naturalCruise;
                        return;
                    }
                }
            }

            // Anti-rolling-wall speed stagger
            if (blockedGap < MinHeadwayM)
            {
                targetSpeed = MathF.Max(24f, blockingSpeed - 1.5f);
            }
            else if (bandOtherLanes >= 2)
            {
                float meanZ = otherAvgZ / bandOtherLanes;
                targetSpeed = car.Z <= meanZ
                    ? MathF.Max(24f, naturalCruise - 14f)
                    : naturalCruise + 12f;
            }
            else
            {
                targetSpeed = naturalCruise;
            }
        }

        private TrafficCar RecycleAhead(
            TrafficCar old,
            float playerZ,
            float[] allLanes,
            bool isLeftHandTraffic)
        {
            float laneX = allLanes[_rng.Next(allLanes.Length)];
            float bestZ = playerZ + 125f + (float)_rng.NextDouble() * 175f;

            for (int pass = 0; pass <= 11; pass++)
            {
                bool sameLaneClash = false;
                int bandCrowdedCount = 0;
                for (int k = 0; k < Capacity; k++)
                {
                    if (!_occupied[k]) continue;
                    TrafficCar other = _slots[k];
                    if (other.Id == old.Id) continue;
                    float dzDiff = MathF.Abs(other.Z - bestZ);
                    if (MathF.Abs(other.X - laneX) < 0.26f && dzDiff < MinHeadwayM)
                    {
                        sameLaneClash = true;
                    }
                    if (dzDiff < 30f)
                    {
                        bandCrowdedCount++;
                    }
                }
                if (!sameLaneClash && bandCrowdedCount < 1) break;
                if (pass == 2 || pass == 6)
                {
                    laneX = allLanes[(HighwayConstants.NearestLaneIndex(laneX) + 1) % allLanes.Length];
                }
                bestZ += 42f;
            }

            // Respect LHT/RHT lane discipline: keep heavy trucks & vans strictly in outer/slow lanes
            int laneIdx = HighwayConstants.NearestLaneIndex(laneX);
            bool isFastLane = isLeftHandTraffic ? laneIdx >= 2 : laneIdx <= 1;
            TrafficKind candidateKind = HighwayTrafficRotation[(_nextId * 3 + laneIdx) % HighwayTrafficRotation.Length];
            TrafficKind kind = (isFastLane && (candidateKind == TrafficKind.HeavyTruck || candidateKind == TrafficKind.Van))
                ? (_nextId % 2 == 0 ? TrafficKind.Sports : TrafficKind.Sedan)
                : candidateKind;

            float baseSpeed = BaseSpeedForKind(kind, _nextId);
            int id = _nextId++;
            return new TrafficCar(
                id: id,
                x: laneX,
                z: bestZ,
                speed: baseSpeed,
                oncoming: false,
                kind: kind,
                color: PickVehicleColor(kind, id),
                branch: RouteBranch.Main,
                reactionDelay: 0f,
                aiState: PettyAiState.Cruising,
                blinkerDir: SignalDirection.None,
                nearMissed: false,
                isRival: old.IsRival);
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

        private static RgbaColor PickVehicleColor(TrafficKind kind, int seq) => kind switch
        {
            TrafficKind.Taxi => RgbaColor.FromHex(0xFFDCA043u),
            TrafficKind.Van => (seq % 2 == 0) ? RgbaColor.FromHex(0xFFE8E6DEu) : RgbaColor.FromHex(0xFF687A96u),
            TrafficKind.HeavyTruck => (seq % 3) switch
            {
                0 => RgbaColor.FromHex(0xFF4A74A1u),
                1 => RgbaColor.FromHex(0xFFC4734Cu),
                _ => RgbaColor.FromHex(0xFF68A885u)
            },
            TrafficKind.Sports => (seq % 3) switch
            {
                0 => RgbaColor.FromHex(0xFFB8453Eu),
                1 => RgbaColor.FromHex(0xFF4B9699u),
                _ => RgbaColor.FromHex(0xFF4A74A1u)
            },
            _ => StylizedCarPalette[Math.Abs(seq) % StylizedCarPalette.Length]
        };

        private static float BaseSpeedForKind(TrafficKind kind, int seed) => kind switch
        {
            TrafficKind.HeavyTruck => 42f + (seed % 4) * 1.8f,
            TrafficKind.Van => 47f + (seed % 4) * 2.0f,
            TrafficKind.Pickup => 52f + (seed % 5) * 2.4f,
            TrafficKind.Suv => 52f + (seed % 5) * 2.4f,
            TrafficKind.Taxi => 55f + (seed % 5) * 2.8f,
            TrafficKind.Sedan => 55f + (seed % 5) * 2.8f,
            TrafficKind.Muscle => 62f + (seed % 5) * 3.2f,
            TrafficKind.Sports => 62f + (seed % 5) * 3.2f,
            _ => 54f
        };
    }
}
