local hind = {}

-- 原作半自动档每发耗 3 发弹药。
function hind.shoot(api)
    local consume = api:isShootingNeedConsumeAmmo()
    if consume and api:getFireMode() == SEMI then
        local extra = math.min(2, api:getAmmoCountInMagazine() - 1)
        if extra > 0 then api:removeAmmoFromMagazine(extra) end
    end
    api:shootOnce(consume)
end

return hind
