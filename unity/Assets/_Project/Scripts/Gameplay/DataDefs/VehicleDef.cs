using SignalTrap.Core;
using UnityEngine;

namespace SignalTrap.Gameplay.DataDefs
{
    /// <summary>
    /// Typed ScriptableObject mirroring vehicles.json entries and converting to <see cref="VehicleDefDto"/>.
    /// </summary>
    [CreateAssetMenu(fileName = "VehicleDef", menuName = "SignalTrap/Data/Vehicle Def")]
    public sealed class VehicleDef : ScriptableObject
    {
        public int id;
        public string displayName = string.Empty;
        public string subtitle = string.Empty;
        public int price;
        public Color primaryColor = Color.white;
        public Color accentColor = Color.white;
        public float baseTopSpeed = 135f;
        public float baseAccel = 58f;
        public float baseHandling = 1.0f;
        public int baseArmor = 100;
        public float baseNitro = 1.0f;
        public string vehicleClass = "STREET";
        public string carKind = "SEDAN";
        public float massKg = 1480f;
        public float widthScale = 1.0f;
        public float heightScale = 1.0f;
        public float maxLeanMult = 1.0f;
        public float offRoadMult = 1.0f;
        public float jumpMult = 1.0f;
        public float gravityMult = 1.0f;
        public float ramPower = 1.0f;
        public float brakeMult = 1.0f;
        public float baseGrip = 1.0f;
        public bool hasWing;
        public bool isPoliceLivery;
        public bool isTaxiLivery;
        public string engineConfig = string.Empty;
        public int displacementCc;
        public int cylinders = 4;
        public int idleRpm = 1350;
        public int redlineRpm = 8000;
        public bool isCvt;
        public string exhaustTag = string.Empty;
        public string powerBadge = string.Empty;
        public string assetPrefabKey = string.Empty;

        public VehicleDefDto ToDto()
        {
            Color32 p = primaryColor;
            Color32 a = accentColor;
            return new VehicleDefDto
            {
                id = id,
                name = displayName,
                subtitle = subtitle,
                price = price,
                primaryColorHex = PackRgb(p),
                accentColorHex = PackRgb(a),
                baseTopSpeed = baseTopSpeed,
                baseAccel = baseAccel,
                baseHandling = baseHandling,
                baseArmor = baseArmor,
                baseNitro = baseNitro,
                vehicleClass = vehicleClass,
                carKind = carKind,
                massKg = massKg,
                widthScale = widthScale,
                heightScale = heightScale,
                maxLeanMult = maxLeanMult,
                offRoadMult = offRoadMult,
                jumpMult = jumpMult,
                gravityMult = gravityMult,
                ramPower = ramPower,
                brakeMult = brakeMult,
                baseGrip = baseGrip,
                hasWing = hasWing,
                isPoliceLivery = isPoliceLivery,
                isTaxiLivery = isTaxiLivery,
                engineConfig = engineConfig,
                displacementCc = displacementCc,
                cylinders = cylinders,
                idleRpm = idleRpm,
                redlineRpm = redlineRpm,
                isCvt = isCvt,
                exhaustTag = exhaustTag,
                powerBadge = powerBadge
            };
        }

        private static uint PackRgb(Color32 c)
        {
            return ((uint)c.r << 16) | ((uint)c.g << 8) | c.b;
        }
    }
}
