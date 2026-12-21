local spool = {}

-- 射速与弹丸共用十二档。首发是起步档，第十二发之后才以满速连射。
function spool.handle_shoot_heat(api)
    local state = api:getCachedScriptData()
    local spin = state and state.spin or 1
    api:setHeatAmount(math.min(spin - 1, api:getHeatMax()))
end

-- 按当前档位的射击间隔判断是否还在连射：错过一发再多等 0.3 秒就整档清零。
-- 枪数据里冷却倍率写 10，calcHeatReduction 返回的正好是距上一发的秒数。
local GRACE = 300

function spool.tick_heat(api, heatTimestamp)
    if api:getHeatAmount() <= 0 then return end
    if api:calcHeatReduction(heatTimestamp) * 1000 > api:getShootInterval() + GRACE then
        api:setHeatAmount(0)
        api:cacheScriptData({spin = 0, time = 0})
    end
end

-- 弹丸每发多一枚，十二枚封顶。原作满转每发耗 4 发弹药，这里按每三枚弹丸多耗一发。
function spool.shoot(api)
    local now = api:getCurrentTimestamp()
    local last = api:getCachedScriptData()
    local count = 1
    if last and last.spin and last.spin > 0 and now >= last.time
            and now - last.time <= api:getShootInterval() + GRACE then
        count = math.min(12, last.spin + 1)
    end
    api:cacheScriptData({spin = count, time = now})
    local consume = api:isShootingNeedConsumeAmmo()
    if consume then
        local extra = math.min(math.ceil(count / 3) - 1, api:getAmmoCountInMagazine() - 1)
        if extra > 0 then api:removeAmmoFromMagazine(extra) end
    end
    api:shootOnce(consume)
end

function spool.modify_property(api, id, current)
    if id == "bullet_amount" then
        local state = api:getCachedScriptData()
        return current * (state and state.spin and state.spin > 0 and state.spin or 1)
    end
    return current
end

return spool
