"""Geometry checks on the final Blockbench files, including rotated faces."""
import numpy as np


def geometry(model, limits):
    # Compare parallel faces that point the same way. Opposite faces of
    # adjoining solids can touch because they are hidden inside the joint.
    place = model._atlas()[1]
    faces = model._quads(place,None,0)
    pts = np.stack([q[0] for q in faces])
    u,v = pts[:,1]-pts[:,0],pts[:,3]-pts[:,0]
    n = np.cross(u,v)
    n /= np.linalg.norm(n,axis=1)[:,None]
    d = np.sum(pts[:,0]*n,axis=1)
    pairs = np.triu(((n@n.T)>.9999999) & (np.abs(d[:,None]-d)<.0999),1)
    for i,j in zip(*np.where(pairs)):
        def overlaps(axis):
            x,y = pts[i]@axis, pts[j]@axis
            return min(x.max(),y.max())-max(x.min(),y.min())>.01
        assert not all(overlaps(axis) for axis in (u[i],v[i],u[j],v[j])), (model.name,i,j)

    for a in model.animations.values():
        for channels in a.tracks.values():
            for keys,_ in channels.values():
                if a.loop=='loop':
                    assert keys[0]==keys[a.length]
    hanging = model.name.startswith(('stage_banner_', 'stage_linearray', 'stage_delay_array'))
    lo,hi = pts.min((0,1)),pts.max((0,1))
    w,h,z = np.array(limits)*16
    if model.name=='stage_planet':
        # The floating model fills the reservation across its eight-second cycle.
        frames = [np.vstack([q[0] for q in model._quads(place,'idle',t/4)]) for t in range(33)]
        lo,hi = np.vstack(frames).min(0),np.vstack(frames).max(0)
    assert np.allclose(lo,[-w/2,-h if hanging else 0,-z/2],atol=.51), (model.name,lo)
    assert np.allclose(hi,[w/2,0 if hanging else h,z/2],atol=.51), (model.name,hi)
