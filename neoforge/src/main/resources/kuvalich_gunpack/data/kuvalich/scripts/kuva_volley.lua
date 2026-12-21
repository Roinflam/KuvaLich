local volley = {}

-- 海克四管、夸塔克开镜四发都是原作的同时击发：点射档一次扣扳机打出四份弹丸，耗四发弹药。
-- 枪数据里点射只记一发，客户端只播一次枪声和后坐。弹匣不足四发时按剩下的弹药打。
local BARRELS = 4

function volley.shoot(api)
    local consume = api:isShootingNeedConsumeAmmo()
    local barrels = 1
    if api:getFireMode() == BURST then
        barrels = BARRELS
        if consume then barrels = math.max(1, math.min(BARRELS, api:getAmmoCountInMagazine())) end
        if consume and barrels > 1 then api:removeAmmoFromMagazine(barrels - 1) end
    end
    api:cacheScriptData({barrels = barrels})
    api:shootOnce(consume)
end

function volley.modify_property(api, id, current)
    if api:getFireMode() ~= BURST then return current end
    if id == "bullet_amount" then
        local state = api:getCachedScriptData()
        return current * (state and state.barrels or BARRELS)
    end
    -- 原作齐射带穿透（海克 0.3 米、夸塔克 0.5 米），这里按多穿一个目标算
    if id == "pierce" then return math.max(current, 2) end
    return current
end

return volley
