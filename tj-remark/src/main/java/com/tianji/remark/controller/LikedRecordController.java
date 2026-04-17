package com.tianji.remark.controller;


import com.tianji.remark.domain.dto.LikeRecordFormDTO;
import com.tianji.remark.service.ILikedRecordService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import java.util.List;
import java.util.Set;

/**
 * <p>
 * 点赞记录表 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-14
 */
@RestController
@RequestMapping("/likes")
@RequiredArgsConstructor
@Api(tags = "点赞记录相关接口")
public class LikedRecordController {
       private final ILikedRecordService likedRecordService;
       @PostMapping
       @ApiOperation(value = "添加点赞记录或取消")
       public void addLikeRecord(@Valid @RequestBody LikeRecordFormDTO likeRecordDto){
              likedRecordService.addLikeRecord(likeRecordDto);
       }
       @GetMapping("/list")
       @ApiOperation(value = "获取点赞记录列表")
       public Set<Long> getLikeRecordList(@RequestParam("bizIds") List<Long> bizIds){
              return likedRecordService.getLikeRecordList(bizIds);
       }

}
