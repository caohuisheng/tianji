package com.tianji.learning.handler;

import com.tianji.common.utils.CollUtils;
import com.tianji.common.utils.DateUtils;
import com.tianji.learning.constants.RedisConstants;
import com.tianji.learning.domain.po.PointsBoard;
import com.tianji.learning.service.IPointsBoardSeasonService;
import com.tianji.learning.service.IPointsBoardService;
import com.tianji.learning.utils.TableInfoContext;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/**
 * @author caohuisheng
 * @version 1.0.0
 * @since 2026/7/19
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PointsBoardPersistentHandler {

    private final IPointsBoardSeasonService seasonService;
    private final IPointsBoardService pointsBoardService;
    private final StringRedisTemplate redisTemplate;

    // @Scheduled(cron = "0 0 3 1 * ?")
    @XxlJob("createTableJob")
    public void createPointsBoardTableOfLastSeason(){
        // 1.获取赛季id
        LocalDate date = LocalDate.now().minusMonths(1);
        Integer seasonId = seasonService.querySeasonByDate(date);
        if(seasonId == null){
            log.error("查询赛季id为空，beginTime:{}", date);
            return;
        }
        // 2.创建积分榜单表
        pointsBoardService.createPointsBoardTable(seasonId);
    }

    @XxlJob("savePointsBoard2DB")
    public void savePointsBoard2DB(){
        // 1.获取redis key
        LocalDate date = LocalDate.now().minusMonths(1);
        String key = RedisConstants.POINTS_BOARD_KEY_PREFIX + date.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        // 2.计算动态表名
        Integer seasonId = seasonService.querySeasonByDate(date);
        String tableName = PointsBoard.TABLE_NAME_PREFIX + seasonId;
        TableInfoContext.setInfo(tableName);
        // 3.分批将redis中的榜单数据保存到数据库
        int shardIndex = XxlJobHelper.getShardIndex(); // 执行器下标
        int shardTotal = XxlJobHelper.getShardTotal(); // 执行器总数
        int pageNo = shardIndex + 1;
        int pageSize = 10;
        while(true){
            // 3.1.从redis中查询榜单数据
            List<PointsBoard> list = pointsBoardService.queryCurrentBoardList(key, pageNo, pageSize);
            if (CollUtils.isEmpty(list)) {
                break;
            }
            list.forEach(p -> {
                p.setId(p.getRank().longValue());
                p.setRank(null);
            });
            // 3.2.保存数据到数据库
            pointsBoardService.saveBatch(list);
            // 3.3.翻页
            pageNo += shardTotal;
        }
        TableInfoContext.clear();
    }

    @XxlJob("clearPointsBoardFromRedis")
    public void clearPointsBoardFromRedis(){
        // 1.获取redis key
        LocalDate date = LocalDate.now().minusMonths(1);
        String key = RedisConstants.POINTS_BOARD_KEY_PREFIX + date.format(DateUtils.POINTS_BOARD_SUFFIX_FORMATTER);
        // 2.删除redis中的积分榜单数据
        redisTemplate.unlink(key);
    }

}
