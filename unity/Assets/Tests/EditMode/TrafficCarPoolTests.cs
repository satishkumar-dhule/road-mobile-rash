using System;
using System.Collections.Generic;
using NUnit.Framework;
using SignalTrap.Core;

namespace SignalTrap.Tests.EditMode
{
    [TestFixture]
    public sealed class TrafficCarPoolTests
    {
        private const float Eps = 1e-4f;

        [Test]
        public void Constructor_DefaultsToCapacitySevenAndValidatesArgs()
        {
            TrafficCarPool pool = new TrafficCarPool();
            Assert.AreEqual(HighwayConstants.TrafficPoolCapacity, pool.Capacity);
            Assert.AreEqual(7, pool.Capacity);
            Assert.AreEqual(0, pool.ActiveCount);

            Assert.Throws<ArgumentOutOfRangeException>(() => new TrafficCarPool(0));
            Assert.Throws<ArgumentOutOfRangeException>(() => new TrafficCarPool(-3, 123));
            Assert.Throws<ArgumentNullException>(() => new TrafficCarPool(7, (Random)null));
        }

        [Test]
        public void ResetForRace_PopulatesWithinCapacityAndRespectsLhtRht()
        {
            TrafficCarPool pool = new TrafficCarPool(7, 101);
            Assert.Throws<ArgumentNullException>(() => pool.ResetForRace(null, RashDifficulty.Street));

            pool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);
            Assert.AreEqual(7, pool.ActiveCount);
            Assert.AreEqual(pool.ActiveCount, pool.CurrentList.Count);
            Assert.AreEqual(HighwayConstants.LaneCentersNorm[3], pool.CurrentList[0].X, Eps);
            Assert.IsTrue(pool.CurrentList[0].IsRival);
            Assert.AreEqual(TrafficKind.Muscle, pool.CurrentList[0].Kind);

            TrackDefDto lhtTrack = new TrackDefDto { isLeftHandTraffic = true };
            pool.ResetForRace(lhtTrack, RashDifficulty.Chill);
            Assert.AreEqual(6, pool.ActiveCount);
            Assert.LessOrEqual(pool.ActiveCount, pool.Capacity);
            Assert.AreEqual(HighwayConstants.LaneCentersNorm[0], pool.CurrentList[0].X, Eps);
            Assert.IsTrue(pool.CurrentList[0].IsRival);

            for (int i = 0; i < pool.CurrentList.Count; i++)
            {
                Assert.AreEqual(PettyAiState.Cruising, pool.CurrentList[i].AiState);
                Assert.IsFalse(pool.CurrentList[i].Oncoming);
            }
        }

        [Test]
        public void LockClosestAdjacentBlockerNow_LocksAdjacentRivalAndSkipsNoneOrTrucks()
        {
            TrafficCarPool pool = new TrafficCarPool(7, 77);
            pool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);

            // Signal None -> always false
            Assert.IsFalse(pool.LockClosestAdjacentBlockerNow(0.22f, 8f, 65f, SignalDirection.None));

            // Rival Muscle sits at rightOuter (0.65), z = 8f; player at 0.22, z = 8f signals right
            int engagedCount = 0;
            TrafficCar lockedCar = default;
            bool locked = pool.LockClosestAdjacentBlockerNow(
                0.22f, 8f, 68f, SignalDirection.Right,
                c =>
                {
                    engagedCount++;
                    lockedCar = c;
                });

            Assert.IsTrue(locked);
            Assert.AreEqual(1, engagedCount);
            Assert.IsTrue(lockedCar.IsRival);
            Assert.AreEqual(PettyAiState.SpeedMatchBlock, lockedCar.AiState);
            Assert.AreEqual(SignalDirection.Left, lockedCar.BlinkerDir);
            Assert.AreEqual(68f, lockedCar.Speed, Eps);

            // Calling again while already locked returns true without firing callback again
            bool lockedAgain = pool.LockClosestAdjacentBlockerNow(
                0.22f, 8f, 68f, SignalDirection.Right,
                _ => engagedCount++);
            Assert.IsTrue(lockedAgain);
            Assert.AreEqual(1, engagedCount);

            // Only HeavyTruck is adjacent around z=112 rightOuter -> should return false
            bool lockedTruck = pool.LockClosestAdjacentBlockerNow(0.22f, 112f, 65f, SignalDirection.Right);
            Assert.IsFalse(lockedTruck);
        }

        [Test]
        public void StepAll_FiresCollisionVaultOverAndNearMissCallbacks()
        {
            // Collision against rival muscle at (0.65, z=8f)
            TrafficCarPool collisionPool = new TrafficCarPool(7, 11);
            collisionPool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);
            int collisions = 0;
            float recordedPush = 0f;
            collisionPool.StepAll(
                0.016f, 0.70f, 8f, 65f, false, SignalDirection.None, false, false, SignalTrapConfig.Default,
                onCollision: (car, pushSide) =>
                {
                    collisions++;
                    recordedPush = pushSide;
                    Assert.AreEqual(PettyAiState.Wrecked, car.AiState);
                });
            Assert.AreEqual(1, collisions);
            Assert.AreEqual(1f, recordedPush, Eps);

            // Vault over rival muscle at (0.65, z=8f) with playerY >= 1.30f
            TrafficCarPool vaultPool = new TrafficCarPool(7, 11);
            vaultPool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);
            int vaults = 0;
            vaultPool.StepAll(
                0.016f, 0.65f, 8f, 65f, false, SignalDirection.None, false, false, SignalTrapConfig.Default,
                playerY: 1.50f,
                onVaultOver: _ => vaults++);
            Assert.AreEqual(1, vaults);

            // Second tick over same car must not double-vault
            vaultPool.StepAll(
                0.016f, 0.65f, 8f, 65f, false, SignalDirection.None, false, false, SignalTrapConfig.Default,
                playerY: 1.50f,
                onVaultOver: _ => vaults++);
            Assert.AreEqual(1, vaults);

            // Near-miss: rival is at (0.65, z=8f); place player slightly ahead (z=12 -> dz=-4) and adjacent (dx=0.35 in [0.24, 0.48]) at >60mph
            TrafficCarPool missPool = new TrafficCarPool(7, 11);
            missPool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);
            int nearMisses = 0;
            missPool.StepAll(
                0.016f, 0.30f, 12f, 75f, false, SignalDirection.None, false, false, SignalTrapConfig.Default,
                onNearMiss: _ => nearMisses++);
            Assert.AreEqual(1, nearMisses);

            // Subsequent tick does not double-count near-miss on same car
            missPool.StepAll(
                0.016f, 0.30f, 12f, 75f, false, SignalDirection.None, false, false, SignalTrapConfig.Default,
                onNearMiss: _ => nearMisses++);
            Assert.AreEqual(1, nearMisses);
        }

        [Test]
        public void StepAll_FiresEngagedAndBaitedCallbacksAndReturnsBlockerCount()
        {
            TrafficCarPool pool = new TrafficCarPool(7, 23);
            pool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Street);

            int engaged = 0;
            int baited = 0;
            float dt = 0.05f;
            int blockers = 0;

            // Rival at (0.65, z=8) with reactionDelay 0.30s; step 8 frames with signal right
            for (int f = 0; f < 8; f++)
            {
                blockers = pool.StepAll(
                    dt, 0.22f, 8f + f * 1.4f, 65f, false, SignalDirection.Right, false, false, SignalTrapConfig.Default,
                    onEngaged: _ => engaged++,
                    onBaited: _ => baited++);
            }

            Assert.GreaterOrEqual(engaged, 1);
            Assert.GreaterOrEqual(blockers, 1);

            // Cancel signal to bait active blocker
            blockers = pool.StepAll(
                dt, 0.22f, 20f, 65f, false, SignalDirection.None, true, false, SignalTrapConfig.Default,
                onEngaged: _ => engaged++,
                onBaited: _ => baited++);

            Assert.GreaterOrEqual(baited, 1);
            Assert.AreEqual(0, blockers);
        }

        [Test]
        public void StepAll_EnforcesPoolBoundsAndRespectsFastLaneDiscipline()
        {
            TrafficCarPool pool = new TrafficCarPool(7, 555);
            pool.ResetForRace(isLeftHandTraffic: false, diff: RashDifficulty.Nightmare);

            float playerZ = 0f;
            for (int tick = 0; tick < 500; tick++)
            {
                playerZ += 85f * HighwayConstants.MphToMs * 0.04f;
                pool.StepAll(0.04f, 0.22f, playerZ, 85f, false, SignalDirection.None, false, false, SignalTrapConfig.Default);

                Assert.LessOrEqual(pool.ActiveCount, pool.Capacity);
                Assert.AreEqual(pool.ActiveCount, pool.CurrentList.Count);
                for (int i = 0; i < pool.CurrentList.Count; i++)
                {
                    TrafficCar c = pool.CurrentList[i];
                    Assert.GreaterOrEqual(c.Z - playerZ, -30f);
                    if (c.Kind == TrafficKind.HeavyTruck || c.Kind == TrafficKind.Van)
                    {
                        Assert.GreaterOrEqual(HighwayConstants.NearestLaneIndex(c.X), 2);
                    }
                }
            }

            List<TrafficCar> listCopy = new List<TrafficCar>();
            Assert.AreEqual(pool.ActiveCount, pool.CopySnapshot(listCopy));
            Assert.AreEqual(pool.ActiveCount, listCopy.Count);

            TrafficCar[] arrayCopy = new TrafficCar[3];
            Assert.AreEqual(3, pool.CopySnapshot(arrayCopy));
            Assert.AreEqual(listCopy[0].Id, arrayCopy[0].Id);

            Assert.Throws<ArgumentNullException>(() => pool.CopySnapshot((List<TrafficCar>)null));
            Assert.Throws<ArgumentNullException>(() => pool.CopySnapshot((TrafficCar[])null));
            Assert.Throws<ArgumentNullException>(() => pool.StepAll(
                0.04f, 0f, 0f, 60f, false, SignalDirection.None, false, (TrackDefDto)null, SignalTrapConfig.Default));
        }

        [Test]
        public void SameSeed_ProducesBitIdenticalReplayAcrossRecycling()
        {
            TrafficCarPool poolA = new TrafficCarPool(7, 98765);
            TrafficCarPool poolB = new TrafficCarPool(7, 98765);
            poolA.ResetForRace(isLeftHandTraffic: true, diff: RashDifficulty.Overdrive);
            poolB.ResetForRace(isLeftHandTraffic: true, diff: RashDifficulty.Overdrive);

            float playerZ = 0f;
            for (int tick = 0; tick < 300; tick++)
            {
                playerZ += 95f * HighwayConstants.MphToMs * 0.05f;
                int blockA = poolA.StepAll(0.05f, -0.22f, playerZ, 95f, false, SignalDirection.None, false, true, SignalTrapConfig.Default);
                int blockB = poolB.StepAll(0.05f, -0.22f, playerZ, 95f, false, SignalDirection.None, false, true, SignalTrapConfig.Default);
                Assert.AreEqual(blockA, blockB);
                Assert.AreEqual(poolA.ActiveCount, poolB.ActiveCount);

                for (int i = 0; i < poolA.ActiveCount; i++)
                {
                    TrafficCar a = poolA.CurrentList[i];
                    TrafficCar b = poolB.CurrentList[i];
                    Assert.AreEqual(a.Id, b.Id);
                    Assert.AreEqual(a.X, b.X);
                    Assert.AreEqual(a.Z, b.Z);
                    Assert.AreEqual(a.Speed, b.Speed);
                    Assert.AreEqual(a.Kind, b.Kind);
                    Assert.AreEqual(a.AiState, b.AiState);
                }
            }
        }
    }
}
